package br.edu.aesa.sgc.documento;

import br.edu.aesa.sgc.catalogo.CatalogoService;
import br.edu.aesa.sgc.catalogo.Opcao;
import br.edu.aesa.sgc.catalogo.TipoOpcao;
import br.edu.aesa.sgc.comum.SituacaoPrazo;
import br.edu.aesa.sgc.historico.HistoricoService;
import br.edu.aesa.sgc.historico.Visibilidade;
import br.edu.aesa.sgc.projeto.*;
import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Regras dos documentos:
 * - Criador e Gerente (gestores) veem e mexem nos documentos das pessoas com login e podem enviar em nome delas.
 * - Colaborador só vê, envia, edita e exclui os próprios.
 * - Documentos de pessoas da agenda particular (sem login) só são vistos e mexidos por quem as cadastrou.
 * - Quem não é do projeto não vê nada (404).
 */
@Service
@Transactional
public class DocumentoService {

    public record Item(Documento documento, SituacaoPrazo situacao) { }

    public record Painel(Projeto projeto, List<Item> itens, boolean gestor, List<Integrante> pessoas,
                         List<Opcao> categorias, Long meuIntegranteId) {

        /**
         * Os documentos de cada pessoa juntos (pessoas em ordem alfabética, categorias em ordem alfabética).
         * Mais de um documento da mesma categoria = versões: o enviado por último é o atual, os outros ficam como anteriores.
         */
        public List<Grupo> porPessoa() {
            Map<Long, Map<Long, List<Item>>> porDono = new java.util.LinkedHashMap<>();
            itens.stream()
                    .sorted(java.util.Comparator.comparing((Item i) -> i.documento().getDono().getNome(), String.CASE_INSENSITIVE_ORDER)
                            .thenComparing(i -> i.documento().getTipo(), String.CASE_INSENSITIVE_ORDER)
                            .thenComparing((Item i) -> i.documento().getEnviadoEm(), java.util.Comparator.reverseOrder())
                            .thenComparing((Item i) -> i.documento().getId(), java.util.Comparator.reverseOrder()))
                    .forEach(i -> porDono.computeIfAbsent(i.documento().getDono().getId(), k -> new java.util.LinkedHashMap<>())
                            .computeIfAbsent(i.documento().getCategoria().getId(), k -> new java.util.ArrayList<>()).add(i));
            return porDono.values().stream().map(categorias -> {
                List<Linha> linhas = categorias.values().stream()
                        .map(versoes -> new Linha(versoes.get(0), versoes.subList(1, versoes.size()))).toList();
                return new Grupo(linhas.get(0).atual().documento().getDono(), linhas);
            }).toList();
        }

        /** Só a versão atual de cada documento conta: um vencido já renovado não é pendência. */
        public long quantos(SituacaoPrazo situacao) {
            return atuais().stream().filter(i -> i.situacao() == situacao).count();
        }

        public List<Item> atuais() {
            return porPessoa().stream().flatMap(g -> g.linhas().stream()).map(Linha::atual).toList();
        }

        public long anteriores() {
            return itens.size() - atuais().size();
        }
    }

    /** Uma pessoa e os documentos dela no projeto, um por categoria (com as versões anteriores). */
    public record Grupo(Integrante pessoa, List<Linha> linhas) { }

    /** A versão atual de um documento e as que ela substituiu (da mais nova para a mais antiga). */
    public record Linha(Item atual, List<Item> anteriores) { }

    /** Documentos de uma pessoa da agenda em um dos projetos, com as categorias que valem lá. */
    /** Documentos de uma pessoa em um projeto. podeEnviar: quem está vendo pode mandar arquivos em nome dela. */
    public record DaPessoa(Projeto projeto, Integrante integrante, List<Item> itens, List<Opcao> categorias,
                           boolean podeEnviar) { }

    private static final Map<String, String> TIPOS = Map.of(
            "pdf", "application/pdf", "png", "image/png", "jpg", "image/jpeg", "jpeg", "image/jpeg",
            "doc", "application/msword",
            "docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "odt", "application/vnd.oasis.opendocument.text", "xls", "application/vnd.ms-excel",
            "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "txt", "text/plain");

    private static final int TAMANHO_NOME = 200;

    private final DocumentoRepository documentos;
    private final ProjetoService projetos;
    private final UsuarioRepository usuarios;
    private final ArmazenamentoDeArquivos armazenamento;
    private final Clock relogio;
    private final HistoricoService historico;
    private final CatalogoService catalogo;
    private final IntegranteRepository integrantes;

    public DocumentoService(DocumentoRepository documentos, ProjetoService projetos, UsuarioRepository usuarios,
                            ArmazenamentoDeArquivos armazenamento, Clock relogio, HistoricoService historico,
                            CatalogoService catalogo, IntegranteRepository integrantes) {
        this.documentos = documentos;
        this.projetos = projetos;
        this.usuarios = usuarios;
        this.armazenamento = armazenamento;
        this.relogio = relogio;
        this.historico = historico;
        this.catalogo = catalogo;
        this.integrantes = integrantes;
    }

    @Transactional(readOnly = true)
    public Painel painel(Long projetoId, String emailLogado) {
        Projeto projeto = projetos.buscar(projetoId, emailLogado);
        Usuario eu = eu(emailLogado);
        boolean gestor = projeto.ehGestor(eu.getId());
        LocalDate hoje = LocalDate.now(relogio);
        List<Item> itens = documentos.findByProjetoIdOrderByEnviadoEmDesc(projetoId).stream()
                .filter(d -> d.visivelPara(eu.getId(), gestor))
                .map(d -> new Item(d, SituacaoPrazo.de(d.getValidade(), hoje)))
                .toList();
        List<Integrante> pessoas = integrantes.doProjeto(projetoId).stream()
                .filter(i -> i.ehUsuario(eu.getId()) || (gestor && (i.temLogin() || i.ehContatoDe(eu.getId()))))
                .toList();
        Long meu = projeto.integranteDoUsuario(eu.getId()).map(Integrante::getId).orElse(null);
        return new Painel(projeto, itens, gestor, pessoas,
                catalogo.disponiveisNoProjeto(TipoOpcao.CATEGORIA_DOC, projeto, eu.getId()), meu);
    }

    /**
     * Todos os documentos de uma pessoa da agenda, projeto a projeto. Só quem a cadastrou vê;
     * projetos dos quais a pessoa logada saiu ficam de fora.
     */
    @Transactional(readOnly = true)
    public List<DaPessoa> daPessoaDaAgenda(Long contatoId, String emailLogado) {
        Usuario eu = eu(emailLogado);
        LocalDate hoje = LocalDate.now(relogio);
        return integrantes.findByContatoId(contatoId).stream()
                .filter(i -> i.ehContatoDe(eu.getId()))
                .flatMap(i -> {
                    Projeto projeto;
                    try {
                        projeto = projetos.buscar(i.getProjeto().getId(), emailLogado);
                    } catch (ProjetoNaoEncontradoException e) {
                        return java.util.stream.Stream.empty();
                    }
                    List<Item> itens = documentos.findByDonoIdOrderByEnviadoEmDesc(i.getId()).stream()
                            .map(d -> new Item(d, SituacaoPrazo.de(d.getValidade(), hoje)))
                            .toList();
                    return java.util.stream.Stream.of(new DaPessoa(projeto, i, itens,
                            catalogo.disponiveisNoProjeto(TipoOpcao.CATEGORIA_DOC, projeto, eu.getId()), true));
                })
                .sorted(java.util.Comparator.comparing((DaPessoa g) -> g.projeto().getNome(), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /**
     * Documentos de uma pessoa com login, nos projetos em que quem está vendo é criador ou gerente
     * (só gestores enxergam e mandam documentos dos outros). Projetos em que a pessoa perdeu o acesso continuam
     * aparecendo enquanto ela estiver na equipe, para os documentos dela não sumirem da vista.
     */
    @Transactional(readOnly = true)
    public List<DaPessoa> daPessoaComLogin(Long usuarioId, String emailLogado) {
        Usuario eu = eu(emailLogado);
        LocalDate hoje = LocalDate.now(relogio);
        return projetos.listarDoUsuario(emailLogado).stream()
                .filter(p -> p.ehGestor(eu.getId()))
                .flatMap(p -> p.integranteDoUsuario(usuarioId).stream()
                        .map(i -> new DaPessoa(p, i,
                                documentos.findByDonoIdOrderByEnviadoEmDesc(i.getId()).stream()
                                        .map(d -> new Item(d, SituacaoPrazo.de(d.getValidade(), hoje)))
                                        .toList(),
                                catalogo.disponiveisNoProjeto(TipoOpcao.CATEGORIA_DOC, p, eu.getId()), true)))
                .sorted(java.util.Comparator.comparing((DaPessoa g) -> g.projeto().getNome(), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /** Envia um arquivo. donoId vazio = a própria pessoa logada. */
    public Documento enviar(Long projetoId, Long donoId, Long categoriaId, LocalDate validade,
                            MultipartFile arquivo, String emailLogado) {
        Projeto projeto = projetos.buscar(projetoId, emailLogado);
        Usuario eu = eu(emailLogado);
        boolean gestor = projeto.ehGestor(eu.getId());
        Integrante dono = donoId == null
                ? projeto.integranteDoUsuario(eu.getId()).orElseThrow(ProjetoNaoEncontradoException::new)
                : projeto.integrante(donoId)
                        .orElseThrow(() -> new RegraDeNegocioException("A pessoa escolhida não faz parte deste projeto."));
        if (dono.getContato() != null) {
            if (!dono.ehContatoDe(eu.getId())) {
                throw new RegraDeNegocioException("A pessoa escolhida não faz parte deste projeto.");
            }
            if (!gestor) {
                throw new SemPermissaoException("Você só pode enviar documentos em seu próprio nome.");
            }
        } else if (!dono.ehUsuario(eu.getId()) && !gestor) {
            throw new SemPermissaoException("Você só pode enviar documentos em seu próprio nome.");
        }
        Opcao categoria = categoria(projeto, eu, categoriaId);
        String nomeArmazenado = armazenamento.guardar(arquivo);
        Documento salvo;
        try {
            salvo = documentos.save(new Documento(projeto, dono, categoria, nomeOriginal(arquivo), nomeArmazenado,
                    tipoPorExtensao(nomeArmazenado), arquivo.getSize(), validade, LocalDateTime.now(relogio)));
        } catch (RuntimeException e) {
            armazenamento.apagar(nomeArmazenado);   // não deixa arquivo órfão se o banco recusar
            throw e;
        }
        historico.registrar(projeto, emailLogado,
                "enviou o documento \"" + categoria.getNome() + "\" de " + dono.getNome(), visibilidadeDe(dono));
        return salvo;
    }

    @Transactional(readOnly = true)
    public Documento buscar(Long documentoId, String emailLogado) {
        Documento doc = documentos.carregar(documentoId).orElseThrow(ProjetoNaoEncontradoException::new);
        Projeto projeto = projetos.buscar(doc.getProjeto().getId(), emailLogado);
        Usuario eu = eu(emailLogado);
        if (!doc.visivelPara(eu.getId(), projeto.ehGestor(eu.getId()))) {
            throw new ProjetoNaoEncontradoException();
        }
        return doc;
    }

    /**
     * Quem pode alterar ou excluir: o próprio dono (se tem conta) ou um gestor (criador/gerente).
     * O colaborador só mexe nos próprios documentos.
     */
    private Documento alteravel(Long documentoId, String emailLogado) {
        Documento doc = buscar(documentoId, emailLogado);
        Long eu = eu(emailLogado).getId();
        if (!doc.getDono().ehUsuario(eu) && !doc.getProjeto().ehGestor(eu)) {
            throw new SemPermissaoException("Você só pode alterar os seus próprios documentos.");
        }
        return doc;
    }

    @Transactional(readOnly = true)
    public List<Opcao> categoriasPara(Documento documento, String emailLogado) {
        Projeto projeto = projetos.buscar(documento.getProjeto().getId(), emailLogado);
        return catalogo.disponiveisNoProjeto(TipoOpcao.CATEGORIA_DOC, projeto, eu(emailLogado).getId());
    }

    public void editar(Long documentoId, Long categoriaId, LocalDate validade, String emailLogado) {
        Documento doc = alteravel(documentoId, emailLogado);
        Projeto projeto = projetos.buscar(doc.getProjeto().getId(), emailLogado);
        Opcao categoria = categoria(projeto, eu(emailLogado), categoriaId);
        doc.alterar(categoria, validade);
        historico.registrar(projeto, emailLogado,
                "alterou o documento \"" + categoria.getNome() + "\" de " + doc.getDono().getNome(), visibilidadeDe(doc.getDono()));
    }

    /**
     * Envia um arquivo novo para um documento: vira a versão atual (mesma pessoa, mesma categoria) e o arquivo
     * de antes fica guardado como versão anterior, visível na tabela de documentos do projeto.
     */
    public Documento novaVersao(Long documentoId, Long categoriaId, LocalDate validade, MultipartFile arquivo,
                                String emailLogado) {
        Documento antigo = alteravel(documentoId, emailLogado);
        Projeto projeto = projetos.buscar(antigo.getProjeto().getId(), emailLogado);
        Opcao categoria = categoria(projeto, eu(emailLogado), categoriaId);
        antigo.alterar(categoria, antigo.getValidade());   // continua sendo versão do mesmo documento
        String nomeArmazenado = armazenamento.guardar(arquivo);
        Documento novo;
        try {
            novo = documentos.save(new Documento(projeto, antigo.getDono(), categoria, nomeOriginal(arquivo), nomeArmazenado,
                    tipoPorExtensao(nomeArmazenado), arquivo.getSize(), validade, LocalDateTime.now(relogio)));
        } catch (RuntimeException e) {
            armazenamento.apagar(nomeArmazenado);
            throw e;
        }
        historico.registrar(projeto, emailLogado, "enviou uma nova versão do documento \"" + categoria.getNome() + "\" de "
                + antigo.getDono().getNome() + " (a anterior ficou guardada)", visibilidadeDe(antigo.getDono()));
        return novo;
    }

    public void excluir(Long documentoId, String emailLogado) {
        Documento doc = alteravel(documentoId, emailLogado);
        historico.registrar(doc.getProjeto(), emailLogado,
                "excluiu o documento \"" + doc.getTipo() + "\" de " + doc.getDono().getNome(), visibilidadeDe(doc.getDono()));
        documentos.delete(doc);
        apagarArquivoDepoisDoCommit(doc.getNomeArmazenado());
    }

    @Transactional(readOnly = true)
    public Resource arquivo(Documento documento) {
        return armazenamento.abrir(documento.getNomeArmazenado());
    }

    /** Só apaga o arquivo se o banco confirmar a exclusão; assim nunca sobra registro sem arquivo. */
    private void apagarArquivoDepoisDoCommit(String nomeArmazenado) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    armazenamento.apagar(nomeArmazenado);
                }
            });
        } else {
            armazenamento.apagar(nomeArmazenado);
        }
    }

    private Opcao categoria(Projeto projeto, Usuario eu, Long categoriaId) {
        return catalogo.escolher(TipoOpcao.CATEGORIA_DOC, projeto, eu.getId(), categoriaId == null ? List.of() : List.of(categoriaId))
                .stream().findFirst()
                .orElseThrow(() -> new RegraDeNegocioException("Escolha uma categoria de documento."));
    }

    private static Visibilidade visibilidadeDe(Integrante dono) {
        return dono.getContato() != null ? Visibilidade.AUTOR : Visibilidade.GESTORES;
    }

    private Usuario eu(String email) {
        return usuarios.findByEmail(email).orElseThrow();
    }

    /** O tipo do arquivo vem da extensão aceita, nunca do que o navegador diz. */
    static String tipoPorExtensao(String nomeArmazenado) {
        String ext = nomeArmazenado.substring(nomeArmazenado.lastIndexOf('.') + 1);
        return TIPOS.getOrDefault(ext, "application/octet-stream");
    }

    static String nomeOriginal(MultipartFile arquivo) {
        String nome = arquivo.getOriginalFilename();
        if (nome == null || nome.isBlank()) {
            return "arquivo";
        }
        String semPasta = nome.replace('\\', '/');
        semPasta = semPasta.substring(semPasta.lastIndexOf('/') + 1);
        return semPasta.length() > TAMANHO_NOME ? semPasta.substring(semPasta.length() - TAMANHO_NOME) : semPasta;
    }
}
