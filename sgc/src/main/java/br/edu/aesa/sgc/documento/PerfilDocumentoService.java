package br.edu.aesa.sgc.documento;

import br.edu.aesa.sgc.catalogo.CatalogoService;
import br.edu.aesa.sgc.catalogo.Opcao;
import br.edu.aesa.sgc.catalogo.TipoOpcao;
import br.edu.aesa.sgc.comum.SituacaoPrazo;
import br.edu.aesa.sgc.contato.Contato;
import br.edu.aesa.sgc.contato.ContatoService;
import br.edu.aesa.sgc.historico.HistoricoPessoasService;
import br.edu.aesa.sgc.historico.HistoricoService;
import br.edu.aesa.sgc.historico.RegistroPessoa.Tipo;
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
import java.util.*;
import java.util.stream.Collectors;

/**
 * Documentos de um perfil (pessoa sem login que quem está logado cadastrou):
 * a lista geral, enviada uma vez só, e a escolha de quais deles entram em cada projeto.
 */
@Service
@Transactional
public class PerfilDocumentoService {

    public record Geral(DocumentoPessoal documento, SituacaoPrazo situacao) { }

    /**
     * Um projeto do perfil: quais documentos gerais estão incluídos nele e quais foram enviados direto no projeto
     * (antes de existir a lista geral, ou pela página de documentos do projeto).
     */
    public record NoProjeto(Projeto projeto, Integrante integrante, Set<Long> incluidos,
                            List<DocumentoService.Item> diretos) { }

    private final DocumentoPessoalRepository pessoais;
    private final DocumentoRepository documentos;
    private final ContatoService contatos;
    private final ProjetoService projetos;
    private final IntegranteRepository integrantes;
    private final UsuarioRepository usuarios;
    private final CatalogoService catalogo;
    private final ArmazenamentoDeArquivos armazenamento;
    private final HistoricoService historico;
    private final HistoricoPessoasService historicoPessoas;
    private final Clock relogio;

    public PerfilDocumentoService(DocumentoPessoalRepository pessoais, DocumentoRepository documentos,
                                  ContatoService contatos, ProjetoService projetos, IntegranteRepository integrantes,
                                  UsuarioRepository usuarios, CatalogoService catalogo,
                                  ArmazenamentoDeArquivos armazenamento, HistoricoService historico,
                                  HistoricoPessoasService historicoPessoas, Clock relogio) {
        this.historicoPessoas = historicoPessoas;
        this.pessoais = pessoais;
        this.documentos = documentos;
        this.contatos = contatos;
        this.projetos = projetos;
        this.integrantes = integrantes;
        this.usuarios = usuarios;
        this.catalogo = catalogo;
        this.armazenamento = armazenamento;
        this.historico = historico;
        this.relogio = relogio;
    }

    // ---------- lista geral ----------

    @Transactional(readOnly = true)
    public List<Geral> gerais(Long contatoId, String emailLogado) {
        contatos.buscar(contatoId, emailLogado);
        LocalDate hoje = LocalDate.now(relogio);
        return pessoais.findByContatoIdAndExcluidoEmIsNullOrderByEnviadoEmDesc(contatoId).stream()
                .map(d -> new Geral(d, SituacaoPrazo.de(d.getValidade(), hoje)))
                .toList();
    }

    /** Categorias para os documentos gerais: as padrão e as criadas por quem está logado. */
    @Transactional(readOnly = true)
    public List<Opcao> categorias(String emailLogado) {
        return catalogo.minhas(TipoOpcao.CATEGORIA_DOC, emailLogado).stream().map(CatalogoService.Item::opcao).toList();
    }

    public DocumentoPessoal enviar(Long contatoId, Long categoriaId, LocalDate validade, MultipartFile arquivo,
                                   String emailLogado) {
        Contato contato = contatos.buscar(contatoId, emailLogado);
        Opcao categoria = categoria(categoriaId, emailLogado);
        String nomeArmazenado = armazenamento.guardar(arquivo);
        try {
            DocumentoPessoal novo = pessoais.save(new DocumentoPessoal(contato, categoria, DocumentoService.nomeOriginal(arquivo),
                    nomeArmazenado, DocumentoService.tipoPorExtensao(nomeArmazenado), arquivo.getSize(), validade,
                    LocalDateTime.now(relogio)));
            historicoPessoas.registrar(contato, Tipo.ENVIO, "enviou " + oDocumento(novo) + " (" + novo.getNomeOriginal() + ")");
            return novo;
        } catch (RuntimeException e) {
            armazenamento.apagar(nomeArmazenado);
            throw e;
        }
    }

    @Transactional(readOnly = true)
    public DocumentoPessoal buscar(Long documentoId, String emailLogado) {
        DocumentoPessoal doc = pessoais.findById(documentoId).orElseThrow(ProjetoNaoEncontradoException::new);
        contatos.buscar(doc.getContato().getId(), emailLogado);   // 404 se o perfil não for de quem pediu
        return doc;
    }

    @Transactional(readOnly = true)
    public Resource arquivo(DocumentoPessoal doc) {
        return armazenamento.abrir(doc.getNomeArmazenado());
    }

    /** Muda categoria e validade; as cópias nos projetos acompanham. */
    public void editar(Long documentoId, Long categoriaId, LocalDate validade, String emailLogado) {
        DocumentoPessoal doc = buscarAtivo(documentoId, emailLogado);
        Opcao categoria = categoria(categoriaId, emailLogado);
        doc.alterar(categoria, validade);
        historicoPessoas.registrar(doc.getContato(), Tipo.EDICAO, "alterou " + oDocumento(doc)
                + (validade == null ? " (sem validade)" : " (válido até " + validade.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")) + ")"));
        for (Documento noProjeto : documentos.findByOrigemId(documentoId)) {
            noProjeto.alterar(categoria, validade);
            historico.registrar(noProjeto.getProjeto(), emailLogado, "alterou o documento \"" + categoria.getNome()
                    + "\" de " + noProjeto.getDono().getNome() + " (pelo perfil)", Visibilidade.AUTOR);
        }
    }

    /**
     * Troca o arquivo de um documento do perfil: o novo assume a categoria, a validade e os projetos em que
     * o antigo estava; o antigo vai para a lixeira ({@value DocumentoPessoal#DIAS_NA_LIXEIRA} dias).
     */
    public DocumentoPessoal substituir(Long documentoId, Long categoriaId, LocalDate validade, MultipartFile arquivo,
                                       String emailLogado) {
        DocumentoPessoal antigo = buscarAtivo(documentoId, emailLogado);
        Opcao categoria = categoria(categoriaId, emailLogado);
        String nomeArmazenado = armazenamento.guardar(arquivo);
        DocumentoPessoal novo;
        try {
            novo = pessoais.save(new DocumentoPessoal(antigo.getContato(), categoria, DocumentoService.nomeOriginal(arquivo),
                    nomeArmazenado, DocumentoService.tipoPorExtensao(nomeArmazenado), arquivo.getSize(), validade,
                    LocalDateTime.now(relogio)));
        } catch (RuntimeException e) {
            armazenamento.apagar(nomeArmazenado);
            throw e;
        }
        Usuario eu = eu(emailLogado);
        List<Long> projetosIncluido = new ArrayList<>();
        for (Documento noProjeto : documentos.findByOrigemId(documentoId)) {
            Projeto projeto = noProjeto.getProjeto();
            Integrante integrante = noProjeto.getDono();
            projetosIncluido.add(projeto.getId());
            retirar(noProjeto, emailLogado);
            documentos.flush();
            try {
                incluir(novo, projeto, integrante, eu, emailLogado);
            } catch (RegraDeNegocioException e) {
                // a nova categoria não vale nesse projeto: o novo fica só no perfil
            }
        }
        antigo.mandarParaLixeira(LocalDateTime.now(relogio), projetosIncluido);
        historicoPessoas.registrar(antigo.getContato(), Tipo.ENVIO, "substituiu o arquivo de " + oDocumento(novo)
                + " por " + novo.getNomeOriginal() + " (o anterior, " + antigo.getNomeOriginal() + ", foi para a lixeira)");
        return novo;
    }

    /**
     * Manda o documento para a lixeira: some da lista e sai dos projetos em que estava incluído
     * (guardando quais eram). Fica lá {@value DocumentoPessoal#DIAS_NA_LIXEIRA} dias e pode ser restaurado.
     */
    public void excluir(Long documentoId, String emailLogado) {
        DocumentoPessoal doc = buscarAtivo(documentoId, emailLogado);
        List<Long> projetosIncluido = new ArrayList<>();
        for (Documento noProjeto : documentos.findByOrigemId(documentoId)) {
            projetosIncluido.add(noProjeto.getProjeto().getId());
            retirar(noProjeto, emailLogado);
        }
        doc.mandarParaLixeira(LocalDateTime.now(relogio), projetosIncluido);
        historicoPessoas.registrar(doc.getContato(), Tipo.LIXEIRA, "excluiu " + oDocumento(doc)
                + " (foi para a lixeira" + (projetosIncluido.isEmpty() ? ")"
                : " e saiu de " + projetos(projetosIncluido.size()) + ")"));
    }

    /** Tira da lixeira e inclui de novo nos projetos em que estava (onde a pessoa ainda está na equipe). */
    public int restaurar(Long documentoId, String emailLogado) {
        DocumentoPessoal doc = buscar(documentoId, emailLogado);
        if (!doc.isNaLixeira()) {
            return 0;
        }
        List<Long> projetosAntes = doc.restaurar();
        Usuario eu = eu(emailLogado);
        int devolvidos = 0;
        for (Integrante i : integrantes.findByContatoId(doc.getContato().getId())) {
            if (!projetosAntes.contains(i.getProjeto().getId()) || !i.ehContatoDe(eu.getId())) {
                continue;
            }
            try {
                Projeto projeto = projetos.buscar(i.getProjeto().getId(), emailLogado);
                if (!projeto.ehGestor(eu.getId())) {
                    continue;   // virou colaborador: não mexe mais nos documentos da equipe
                }
                incluir(doc, projeto, i, eu, emailLogado);
                devolvidos++;
            } catch (ProjetoNaoEncontradoException | RegraDeNegocioException e) {
                // saí do projeto ou a categoria não vale mais lá: fica só no perfil
            }
        }
        historicoPessoas.registrar(doc.getContato(), Tipo.RESTAURACAO, "restaurou " + oDocumento(doc)
                + " da lixeira" + (devolvidos == 0 ? "" : " (voltou para " + projetos(devolvidos) + ")"));
        return devolvidos;
    }

    /** Apaga de vez um documento que já está na lixeira. */
    public void excluirDeVez(Long documentoId, String emailLogado) {
        DocumentoPessoal doc = buscar(documentoId, emailLogado);
        if (!doc.isNaLixeira()) {
            throw new RegraDeNegocioException("Só dá para apagar de vez o que já está na lixeira.");
        }
        historicoPessoas.registrar(doc.getContato(), Tipo.APAGADO, "apagou de vez " + oDocumento(doc));
        pessoais.delete(doc);
        apagarDepoisDoCommit(doc.getNomeArmazenado());
    }

    @Transactional(readOnly = true)
    public List<DocumentoPessoal> lixeira(Long contatoId, String emailLogado) {
        contatos.buscar(contatoId, emailLogado);
        return pessoais.findByContatoIdAndExcluidoEmIsNotNullOrderByExcluidoEmDesc(contatoId);
    }

    /** A lixeira de todos os meus perfis (página /lixeira), do que foi excluído por último para o primeiro. */
    @Transactional(readOnly = true)
    public List<DocumentoPessoal> lixeiraDoUsuario(String emailLogado) {
        return pessoais.lixeiraDoDono(eu(emailLogado).getId());
    }

    /** Apaga de vez o que passou do prazo na lixeira. Devolve quantos foram apagados. */
    public int limparLixeira() {
        List<DocumentoPessoal> vencidos = pessoais.findByExcluidoEmBefore(
                LocalDateTime.now(relogio).minusDays(DocumentoPessoal.DIAS_NA_LIXEIRA));
        for (DocumentoPessoal doc : vencidos) {
            historicoPessoas.registrarAutomatico(doc.getContato(), Tipo.APAGADO, "A lixeira apagou de vez "
                    + oDocumento(doc) + " depois de " + DocumentoPessoal.DIAS_NA_LIXEIRA + " dias");
            pessoais.delete(doc);
            apagarDepoisDoCommit(doc.getNomeArmazenado());
        }
        return vencidos.size();
    }

    /** Como {@link #buscar}, mas só documentos fora da lixeira (para editar e excluir). */
    private DocumentoPessoal buscarAtivo(Long documentoId, String emailLogado) {
        DocumentoPessoal doc = buscar(documentoId, emailLogado);
        if (doc.isNaLixeira()) {
            throw new ProjetoNaoEncontradoException();
        }
        return doc;
    }

    // ---------- projetos ----------

    /** Os projetos (que eu vejo) em que o perfil está na equipe, com o que já está incluído em cada um. */
    @Transactional(readOnly = true)
    public List<NoProjeto> noProjetos(Long contatoId, String emailLogado) {
        contatos.buscar(contatoId, emailLogado);
        Long eu = eu(emailLogado).getId();
        LocalDate hoje = LocalDate.now(relogio);
        List<NoProjeto> lista = new ArrayList<>();
        for (Integrante i : integrantes.findByContatoId(contatoId)) {
            if (!i.ehContatoDe(eu)) {
                continue;
            }
            Projeto projeto;
            try {
                projeto = projetos.buscar(i.getProjeto().getId(), emailLogado);
            } catch (ProjetoNaoEncontradoException e) {
                continue;   // saí do projeto
            }
            if (!projeto.ehGestor(eu)) {
                continue;   // colaborador não mexe nos documentos da equipe
            }
            List<Documento> doIntegrante = documentos.findByDonoIdOrderByEnviadoEmDesc(i.getId());
            Set<Long> incluidos = doIntegrante.stream().filter(d -> d.getOrigem() != null)
                    .map(d -> d.getOrigem().getId()).collect(Collectors.toSet());
            List<DocumentoService.Item> diretos = doIntegrante.stream().filter(d -> d.getOrigem() == null)
                    .map(d -> new DocumentoService.Item(d, SituacaoPrazo.de(d.getValidade(), hoje))).toList();
            lista.add(new NoProjeto(projeto, i, incluidos, diretos));
        }
        lista.sort(Comparator.comparing(n -> n.projeto().getNome(), String.CASE_INSENSITIVE_ORDER));
        return lista;
    }

    /**
     * Grava quais documentos gerais entram no projeto: os marcados que ainda não estavam são incluídos
     * (o arquivo é copiado para o projeto) e os desmarcados saem.
     */
    public void definirInclusoes(Long contatoId, Long projetoId, Collection<Long> marcados, String emailLogado) {
        contatos.buscar(contatoId, emailLogado);
        Projeto projeto = projetos.buscar(projetoId, emailLogado);
        Usuario eu = eu(emailLogado);
        if (!projeto.ehGestor(eu.getId())) {
            throw new SemPermissaoException("Só o proprietário e os gestores mexem nos documentos da equipe.");
        }
        Integrante integrante = integrantes.findByContatoId(contatoId).stream()
                .filter(i -> i.getProjeto().getId().equals(projetoId) && i.ehContatoDe(eu.getId()))
                .findFirst()
                .orElseThrow(() -> new RegraDeNegocioException("Esta pessoa não está na equipe deste projeto."));

        Set<Long> querIncluidos = marcados == null ? Set.of() : new HashSet<>(marcados);
        Map<Long, DocumentoPessoal> dele = pessoais.findByContatoIdAndExcluidoEmIsNullOrderByEnviadoEmDesc(contatoId).stream()
                .collect(Collectors.toMap(DocumentoPessoal::getId, d -> d));
        if (!dele.keySet().containsAll(querIncluidos)) {
            throw new RegraDeNegocioException("Algum documento escolhido não é desta pessoa.");
        }

        Map<Long, Documento> jaIncluidos = new HashMap<>();
        for (Documento d : documentos.findByDonoIdOrderByEnviadoEmDesc(integrante.getId())) {
            if (d.getOrigem() != null) {
                jaIncluidos.put(d.getOrigem().getId(), d);
            }
        }
        for (Map.Entry<Long, Documento> e : jaIncluidos.entrySet()) {
            if (!querIncluidos.contains(e.getKey())) {
                retirar(e.getValue(), emailLogado);
                historicoPessoas.registrar(integrante.getContato(), Tipo.PROJETO, "retirou "
                        + oDocumento(e.getValue().getOrigem()) + " do projeto " + projeto.getNome());
            }
        }
        for (Long id : querIncluidos) {
            if (!jaIncluidos.containsKey(id)) {
                incluir(dele.get(id), projeto, integrante, eu, emailLogado);
                historicoPessoas.registrar(integrante.getContato(), Tipo.PROJETO, "incluiu "
                        + oDocumento(dele.get(id)) + " no projeto " + projeto.getNome());
            }
        }
    }

    /** Um documento enviado direto no projeto vira geral do perfil (e continua no projeto, agora ligado a ele). */
    public void tornarGeral(Long documentoId, Long contatoId, String emailLogado) {
        Contato contato = contatos.buscar(contatoId, emailLogado);
        Documento doc = documentos.carregar(documentoId).orElseThrow(ProjetoNaoEncontradoException::new);
        if (doc.getDono().getContato() == null || !doc.getDono().getContato().getId().equals(contatoId)
                || !doc.visivelPara(eu(emailLogado).getId(), false)) {
            throw new ProjetoNaoEncontradoException();
        }
        if (doc.getOrigem() != null) {
            return;   // já é
        }
        String copia = armazenamento.copiar(doc.getNomeArmazenado());
        DocumentoPessoal geral = pessoais.save(new DocumentoPessoal(contato, doc.getCategoria(), doc.getNomeOriginal(),
                copia, doc.getContentType(), doc.getTamanho(), doc.getValidade(), doc.getEnviadoEm()));
        doc.vincularOrigem(geral);
        historicoPessoas.registrar(contato, Tipo.ENVIO, "levou " + oDocumento(geral)
                + " do projeto " + doc.getProjeto().getNome() + " para o perfil");
    }

    // ---------- apoio ----------

    private void incluir(DocumentoPessoal geral, Projeto projeto, Integrante integrante, Usuario eu, String emailLogado) {
        Opcao categoria = catalogo.escolher(TipoOpcao.CATEGORIA_DOC, projeto, eu.getId(), List.of(geral.getCategoria().getId()))
                .stream().findFirst()
                .orElseThrow(() -> new RegraDeNegocioException("A categoria \"" + geral.getTipo()
                        + "\" não pode ser usada no projeto " + projeto.getNome() + "."));
        String copia = armazenamento.copiar(geral.getNomeArmazenado());
        Documento novo;
        try {
            novo = new Documento(projeto, integrante, categoria, geral.getNomeOriginal(), copia,
                    geral.getContentType(), geral.getTamanho(), geral.getValidade(), LocalDateTime.now(relogio));
            novo.vincularOrigem(geral);
            documentos.save(novo);
        } catch (RuntimeException e) {
            armazenamento.apagar(copia);
            throw e;
        }
        historico.registrar(projeto, emailLogado,
                "incluiu o documento \"" + categoria.getNome() + "\" de " + integrante.getNome(), Visibilidade.AUTOR);
    }

    private void retirar(Documento noProjeto, String emailLogado) {
        historico.registrar(noProjeto.getProjeto(), emailLogado,
                "retirou o documento \"" + noProjeto.getTipo() + "\" de " + noProjeto.getDono().getNome(), Visibilidade.AUTOR);
        documentos.delete(noProjeto);
        apagarDepoisDoCommit(noProjeto.getNomeArmazenado());
    }

    private Opcao categoria(Long categoriaId, String emailLogado) {
        return categorias(emailLogado).stream()
                .filter(o -> o.getId().equals(categoriaId))
                .findFirst()
                .orElseThrow(() -> new RegraDeNegocioException("Escolha uma categoria de documento."));
    }

    /** "o documento "RG" de Zé", para o histórico de Pessoas. */
    private static String oDocumento(DocumentoPessoal doc) {
        return "o documento \"" + doc.getTipo() + "\" de " + doc.getContato().getNome();
    }

    private static String projetos(int n) {
        return n == 1 ? "1 projeto" : n + " projetos";
    }

    private Usuario eu(String email) {
        return usuarios.findByEmail(email).orElseThrow();
    }

    /** Só apaga o arquivo se o banco confirmar; assim nunca sobra registro sem arquivo. */
    private void apagarDepoisDoCommit(String nomeArmazenado) {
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
}
