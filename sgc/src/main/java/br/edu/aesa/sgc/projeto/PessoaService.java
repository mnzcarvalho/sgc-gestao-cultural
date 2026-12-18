package br.edu.aesa.sgc.projeto;

import br.edu.aesa.sgc.comum.SituacaoPrazo;
import br.edu.aesa.sgc.contato.Contato;
import br.edu.aesa.sgc.contato.ContatoService;
import br.edu.aesa.sgc.documento.DocumentoService;
import br.edu.aesa.sgc.edital.Edital;
import br.edu.aesa.sgc.edital.EditalRepository;
import br.edu.aesa.sgc.edital.StatusInscricao;
import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * As pessoas de quem está logado: a agenda particular e quem divide projetos com ele.
 * Para cada pessoa monta a "ficha": documentos (editáveis) e projetos em que está agora ou de que já participou.
 */
@Service
@Transactional(readOnly = true)
public class PessoaService {

    public record Vinculo(Long projetoId, String projetoNome, Papel papel) { }

    public record Colega(Long id, String nome, String email, List<Vinculo> vinculos) { }

    /** Por que um projeto está em "Já participou". */
    public enum Motivo {
        PARTICIPANDO("Participando"),
        CONCLUIDO("Projeto concluído"),
        SAIU("Saiu da equipe");

        private final String rotulo;

        Motivo(String rotulo) { this.rotulo = rotulo; }

        public String getRotulo() { return rotulo; }
    }

    /** Um projeto na ficha da pessoa. "papel" é a função (agenda) ou o papel de acesso (quem tem login). */
    public record ProjetoDaPessoa(Long projetoId, String projetoNome, String papel, Motivo motivo, LocalDate saiuEm) { }

    public record Ficha(String nome, String email, String telefone, String observacao, String fotoUrl,
                        Long contatoId, Long usuarioId,
                        List<ProjetoDaPessoa> atuais, List<ProjetoDaPessoa> anteriores,
                        List<DocumentoService.DaPessoa> documentos) {

        public long totalDocumentos() {
            return documentos.stream().mapToLong(g -> g.itens().size()).sum();
        }

        public long quantos(SituacaoPrazo situacao) {
            return documentos.stream().flatMap(g -> g.itens().stream()).filter(i -> i.situacao() == situacao).count();
        }

        public boolean daAgenda() { return contatoId != null; }
    }

    /** Números da linha da pessoa na lista da agenda. */
    public record Resumo(long atuais, long anteriores, long documentos, long vencidos, long vencendo) { }

    private static final Set<StatusInscricao> FIM = EnumSet.of(StatusInscricao.CONCLUIDO, StatusInscricao.NAO_CONTEMPLADO);

    private final UsuarioRepository usuarios;
    private final ProjetoRepository projetos;
    private final ParticipacaoRepository participacoes;
    private final IntegranteRepository integrantes;
    private final SaidaEquipeRepository saidas;
    private final EditalRepository editais;
    private final ContatoService contatos;
    private final DocumentoService documentos;
    private final br.edu.aesa.sgc.documento.PerfilDocumentoService perfilDocumentos;
    private final Clock relogio;

    public PessoaService(UsuarioRepository usuarios, ProjetoRepository projetos, ParticipacaoRepository participacoes,
                         IntegranteRepository integrantes, SaidaEquipeRepository saidas, EditalRepository editais,
                         ContatoService contatos, DocumentoService documentos,
                         br.edu.aesa.sgc.documento.PerfilDocumentoService perfilDocumentos, Clock relogio) {
        this.perfilDocumentos = perfilDocumentos;
        this.usuarios = usuarios;
        this.projetos = projetos;
        this.participacoes = participacoes;
        this.integrantes = integrantes;
        this.saidas = saidas;
        this.editais = editais;
        this.contatos = contatos;
        this.documentos = documentos;
        this.relogio = relogio;
    }

    public List<Colega> listarColegas(String emailLogado) {
        Usuario eu = usuarios.findByEmail(emailLogado).orElseThrow();
        List<Long> ids = projetos.findDoUsuario(eu.getId()).stream().map(Projeto::getId).toList();
        if (ids.isEmpty()) {
            return List.of();
        }
        Map<Long, Colega> porPessoa = new LinkedHashMap<>();
        for (Participacao pa : participacoes.findDosProjetos(ids)) {
            Usuario u = pa.getUsuario();
            if (u.getId().equals(eu.getId())) {
                continue;
            }
            porPessoa.computeIfAbsent(u.getId(), k -> new Colega(u.getId(), u.getNome(), u.getEmail(), new ArrayList<>()))
                    .vinculos().add(new Vinculo(pa.getProjeto().getId(), pa.getProjeto().getNome(), pa.getPapel()));
        }
        return porPessoa.values().stream().sorted(Comparator.comparing(c -> c.nome().toLowerCase())).toList();
    }

    /**
     * Projeto concluído: o prazo final já passou, ou todos os editais dele terminaram
     * (concluído ou não contemplado). Projeto sem prazo e sem editais segue em andamento.
     */
    public boolean concluido(Projeto projeto) {
        LocalDate hoje = LocalDate.now(relogio);
        if (projeto.getPrazoFinal() != null && projeto.getPrazoFinal().isBefore(hoje)) {
            return true;
        }
        List<Edital> doProjeto = editais.findByProjetoIdOrderByPrazoInscricaoAsc(projeto.getId());
        return !doProjeto.isEmpty() && doProjeto.stream().allMatch(e -> FIM.contains(e.getStatus()));
    }

    // ---------- pessoa da agenda ----------

    public Ficha fichaDaAgenda(Long contatoId, String emailLogado) {
        Contato contato = contatos.buscar(contatoId, emailLogado);   // 404 se não for da agenda de quem pediu
        Usuario eu = usuarios.findByEmail(emailLogado).orElseThrow();
        Set<Long> meus = idsDosMeusProjetos(eu);

        List<ProjetoDaPessoa> atuais = new ArrayList<>();
        List<ProjetoDaPessoa> anteriores = new ArrayList<>();
        Set<Long> naEquipe = new HashSet<>();
        for (Integrante i : integrantes.findByContatoId(contatoId)) {
            Projeto p = i.getProjeto();
            if (!meus.contains(p.getId())) {
                continue;   // saí do projeto: ele não aparece mais para mim
            }
            naEquipe.add(p.getId());
            String funcoes = i.getFuncoes().stream().map(f -> f.getNome()).collect(Collectors.joining(", "));
            boolean fim = concluido(p);
            (fim ? anteriores : atuais).add(new ProjetoDaPessoa(p.getId(), p.getNome(), funcoes,
                    fim ? Motivo.CONCLUIDO : Motivo.PARTICIPANDO, null));
        }
        acrescentarSaidas(saidas.doContato(contatoId), naEquipe, meus, anteriores);

        // os documentos do perfil ficam em PerfilDocumentoService (lista geral + inclusão em cada projeto)
        return new Ficha(contato.getNome(), contato.getEmail(), contato.getTelefone(), contato.getObservacao(), null,
                contatoId, null, ordenar(atuais), ordenar(anteriores), List.of());
    }

    /** Linha de cada perfil: projetos agora / antes e documentos (gerais e enviados direto nos projetos) com problema. */
    public Map<Long, Resumo> resumoDaAgenda(String emailLogado) {
        Map<Long, Resumo> resumo = new HashMap<>();
        for (ContatoService.Item item : contatos.listar(emailLogado)) {
            Long id = item.contato().getId();
            Ficha f = fichaDaAgenda(id, emailLogado);
            List<SituacaoPrazo> situacoes = new ArrayList<>();
            perfilDocumentos.gerais(id, emailLogado).forEach(g -> situacoes.add(g.situacao()));
            perfilDocumentos.noProjetos(id, emailLogado).forEach(n -> n.diretos().forEach(d -> situacoes.add(d.situacao())));
            resumo.put(id, new Resumo(f.atuais().size(), f.anteriores().size(), situacoes.size(),
                    situacoes.stream().filter(s -> s == SituacaoPrazo.VENCIDO).count(),
                    situacoes.stream().filter(s -> s == SituacaoPrazo.PROXIMO).count()));
        }
        return resumo;
    }

    // ---------- pessoa com login ----------

    /** Só abre a ficha de quem está ou esteve na equipe de algum projeto meu; para os demais, a pessoa "não existe". */
    public Ficha fichaDoColega(Long usuarioId, String emailLogado) {
        Usuario eu = usuarios.findByEmail(emailLogado).orElseThrow();
        Usuario colega = usuarios.findById(usuarioId).orElseThrow(ProjetoNaoEncontradoException::new);
        List<Projeto> meusProjetos = projetos.findDoUsuario(eu.getId());
        Set<Long> meus = meusProjetos.stream().map(Projeto::getId).collect(Collectors.toSet());

        List<ProjetoDaPessoa> atuais = new ArrayList<>();
        List<ProjetoDaPessoa> anteriores = new ArrayList<>();
        Set<Long> comAcesso = new HashSet<>();
        List<Projeto> semAcesso = new ArrayList<>();
        for (Projeto p : meusProjetos) {
            String papeis = p.getParticipacoes().stream()
                    .filter(pa -> pa.getUsuario().getId().equals(usuarioId))
                    .map(pa -> pa.getPapel().getRotulo())
                    .collect(Collectors.joining(", "));
            if (papeis.isEmpty()) {
                if (p.integranteDoUsuario(usuarioId).isPresent()) {
                    semAcesso.add(p);   // continua listada na equipe, mas sem papel: saiu
                }
                continue;
            }
            comAcesso.add(p.getId());
            boolean fim = concluido(p);
            (fim ? anteriores : atuais).add(new ProjetoDaPessoa(p.getId(), p.getNome(), papeis,
                    fim ? Motivo.CONCLUIDO : Motivo.PARTICIPANDO, null));
        }
        Set<Long> listados = acrescentarSaidas(saidas.doUsuario(usuarioId), comAcesso, meus, anteriores);
        semAcesso.stream().filter(p -> listados.add(p.getId()))   // saiu antes de o sistema guardar a data
                .forEach(p -> anteriores.add(new ProjetoDaPessoa(p.getId(), p.getNome(), null, Motivo.SAIU, null)));
        if (atuais.isEmpty() && anteriores.isEmpty()) {
            throw new ProjetoNaoEncontradoException();
        }
        return new Ficha(colega.getNome(), colega.getEmail(), null, null, colega.getFotoUrl(),
                null, usuarioId, ordenar(atuais), ordenar(anteriores),
                documentos.daPessoaComLogin(usuarioId, emailLogado));
    }

    /**
     * Uma pessoa com login vista dentro de um projeto: papel, funções, contato, os documentos dela neste projeto
     * e os outros projetos que temos juntos. Só o criador e os gerentes do projeto abrem esta página.
     */
    public record NoProjeto(Projeto projeto, Integrante integrante, Usuario usuario, String papeis,
                            DocumentoService.DaPessoa documentos, List<ProjetoDaPessoa> outrosAtuais,
                            List<ProjetoDaPessoa> anteriores) { }

    @Transactional(readOnly = true)
    public NoProjeto pessoaNoProjeto(Long projetoId, Long usuarioId, String emailLogado) {
        Usuario eu = usuarios.findByEmail(emailLogado).orElseThrow();
        Projeto projeto = projetos.findVisivel(projetoId, eu.getId()).orElseThrow(ProjetoNaoEncontradoException::new);
        if (!projeto.ehGestor(eu.getId())) {
            throw new SemPermissaoException("Só o proprietário e os gestores do projeto abrem a página das pessoas da equipe.");
        }
        Integrante integrante = projeto.integranteDoUsuario(usuarioId).orElseThrow(ProjetoNaoEncontradoException::new);
        org.hibernate.Hibernate.initialize(integrante.getFuncoes());   // a página lê as funções depois da transação
        String papeis = projeto.getParticipacoes().stream()
                .filter(pa -> pa.getUsuario().getId().equals(usuarioId))
                .map(pa -> pa.getPapel().name())
                .collect(Collectors.joining(", "));
        DocumentoService.DaPessoa docs = documentos.daPessoaComLogin(usuarioId, emailLogado).stream()
                .filter(g -> g.projeto().getId().equals(projetoId))
                .findFirst().orElse(null);
        Ficha ficha = fichaDoColega(usuarioId, emailLogado);
        List<ProjetoDaPessoa> outros = ficha.atuais().stream().filter(p -> !p.projetoId().equals(projetoId)).toList();
        List<ProjetoDaPessoa> antes = ficha.anteriores().stream().filter(p -> !p.projetoId().equals(projetoId)).toList();
        return new NoProjeto(projeto, integrante, integrante.getUsuario(), papeis, docs, outros, antes);
    }

    /** Um perfil da minha agenda dentro do projeto: a mesma página das pessoas com login, sem sair do projeto. */
    @Transactional(readOnly = true)
    public NoProjeto perfilNoProjeto(Long projetoId, Long contatoId, String emailLogado) {
        Usuario eu = usuarios.findByEmail(emailLogado).orElseThrow();
        Projeto projeto = projetos.findVisivel(projetoId, eu.getId()).orElseThrow(ProjetoNaoEncontradoException::new);
        if (!projeto.ehGestor(eu.getId())) {
            throw new SemPermissaoException("Só o proprietário e os gestores do projeto abrem a página das pessoas da equipe.");
        }
        Integrante integrante = projeto.getIntegrantes().stream()
                .filter(i -> i.getContato() != null && i.getContato().getId().equals(contatoId) && i.ehContatoDe(eu.getId()))
                .findFirst().orElseThrow(ProjetoNaoEncontradoException::new);
        org.hibernate.Hibernate.initialize(integrante.getFuncoes());
        DocumentoService.DaPessoa docs = documentos.daPessoaDaAgenda(contatoId, emailLogado).stream()
                .filter(g -> g.projeto().getId().equals(projetoId))
                .findFirst().orElse(null);
        Ficha ficha = fichaDaAgenda(contatoId, emailLogado);
        List<ProjetoDaPessoa> outros = ficha.atuais().stream().filter(p -> !p.projetoId().equals(projetoId)).toList();
        List<ProjetoDaPessoa> antes = ficha.anteriores().stream().filter(p -> !p.projetoId().equals(projetoId)).toList();
        return new NoProjeto(projeto, integrante, null, "", docs, outros, antes);
    }

    // ---------- apoio ----------

    /** Projetos de onde a pessoa saiu (a saída mais recente de cada um), só os que eu também vejo e onde ela não voltou. */
    private static Set<Long> acrescentarSaidas(List<SaidaEquipe> lista, Set<Long> aindaNaEquipe, Set<Long> meus,
                                               List<ProjetoDaPessoa> anteriores) {
        Set<Long> vistos = new HashSet<>(aindaNaEquipe);
        for (SaidaEquipe s : lista) {   // já vem da mais recente para a mais antiga
            Projeto p = s.getProjeto();
            if (!meus.contains(p.getId()) || !vistos.add(p.getId())) {
                continue;
            }
            anteriores.add(new ProjetoDaPessoa(p.getId(), p.getNome(), null, Motivo.SAIU, s.getSaiuEm()));
        }
        return vistos;
    }

    private Set<Long> idsDosMeusProjetos(Usuario eu) {
        return projetos.findDoUsuario(eu.getId()).stream().map(Projeto::getId).collect(Collectors.toSet());
    }

    private static List<ProjetoDaPessoa> ordenar(List<ProjetoDaPessoa> lista) {
        return lista.stream().sorted(Comparator.comparing(ProjetoDaPessoa::projetoNome, String.CASE_INSENSITIVE_ORDER)).toList();
    }
}
