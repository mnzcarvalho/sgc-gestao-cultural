package br.edu.aesa.sgc.chat;

import br.edu.aesa.sgc.projeto.PessoaService;
import br.edu.aesa.sgc.projeto.Projeto;
import br.edu.aesa.sgc.projeto.ProjetoService;
import br.edu.aesa.sgc.projeto.RegraDeNegocioException;
import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Chat do projeto (toda a equipe com acesso) e chat pessoal (entre duas pessoas que dividem algum projeto).
 * Quem deixa de dividir projeto com alguém ainda lê a conversa antiga, mas não envia mais.
 */
@Service
@Transactional
public class ChatService {

    /** Quantas mensagens a conversa mostra ao abrir (as mais recentes). */
    static final int LIMITE = 200;

    public enum Tipo { PROJETO, PESSOA }

    /** Uma linha da lista de conversas. */
    public record Conversa(Tipo tipo, Long id, String nome, String inicial, String fotoUrl,
                           Mensagem ultima, long naoLidas) {
        public String url() {
            return (tipo == Tipo.PROJETO ? "/chat/projetos/" : "/chat/pessoas/") + id;
        }

        /** Resumo da última mensagem, ex.: "Você: ensaio às 19h" ou "Ana: chegou o edital". */
        public String previa(String meuEmail) {
            if (ultima == null) {
                return null;
            }
            Usuario autor = ultima.getRemetente();
            String quem = autor.getEmail().equals(meuEmail) ? "Você" : autor.getNome().strip().split("\\s+")[0];
            String texto = ultima.getTexto().replaceAll("\\s+", " ");
            return quem + ": " + (texto.length() > 60 ? texto.substring(0, 59) + "…" : texto);
        }
    }

    public record Painel(List<Conversa> projetos, List<Conversa> pessoas) { }

    /** Uma conversa aberta. */
    public record Tela(Conversa conversa, String detalhe, List<Mensagem> mensagens, Long meuId,
                       boolean podeEnviar, Long ultimoId) { }

    private final MensagemRepository mensagens;
    private final LeituraChatRepository leituras;
    private final UsuarioRepository usuarios;
    private final ProjetoService projetos;
    private final PessoaService pessoas;
    private final Clock relogio;

    public ChatService(MensagemRepository mensagens, LeituraChatRepository leituras, UsuarioRepository usuarios,
                       ProjetoService projetos, PessoaService pessoas, Clock relogio) {
        this.mensagens = mensagens;
        this.leituras = leituras;
        this.usuarios = usuarios;
        this.projetos = projetos;
        this.pessoas = pessoas;
        this.relogio = relogio;
    }

    // ---------- lista de conversas ----------

    @Transactional(readOnly = true)
    public Painel painel(String emailLogado) {
        Usuario eu = usuario(emailLogado);

        List<Projeto> meus = projetos.listarDoUsuario(emailLogado);
        List<Long> projetoIds = meus.stream().map(Projeto::getId).toList();
        Map<Long, Long> ultimaPorProjeto = projetoIds.isEmpty() ? Map.of() : mapa(mensagens.ultimasDosProjetos(projetoIds));
        Map<Long, Long> naoLidasProjeto = projetoIds.isEmpty() ? Map.of() : mapa(mensagens.naoLidasPorProjeto(projetoIds, eu.getId()));

        Map<Long, Long> ultimaPorPessoa = mapa(mensagens.ultimasEnviadas(eu.getId()));
        mapa(mensagens.ultimasRecebidas(eu.getId())).forEach((pessoa, id) -> ultimaPorPessoa.merge(pessoa, id, Math::max));
        Map<Long, Long> naoLidasPessoa = mapa(mensagens.naoLidasPessoais(eu.getId()));

        Set<Long> ultimasIds = new HashSet<>(ultimaPorProjeto.values());
        ultimasIds.addAll(ultimaPorPessoa.values());
        Map<Long, Mensagem> ultimas = new HashMap<>();
        mensagens.findAllById(ultimasIds).forEach(m -> ultimas.put(m.getId(), m));

        List<Conversa> deProjetos = new ArrayList<>();
        for (Projeto p : meus) {
            deProjetos.add(new Conversa(Tipo.PROJETO, p.getId(), p.getNome(), inicial(p.getNome()), null,
                    ultimas.get(ultimaPorProjeto.get(p.getId())), naoLidasProjeto.getOrDefault(p.getId(), 0L)));
        }

        // Pessoas: quem divide projeto comigo e quem já conversou comigo.
        Map<Long, Usuario> parceiros = new LinkedHashMap<>();
        for (PessoaService.Colega c : pessoas.listarColegas(emailLogado)) {
            usuarios.findById(c.id()).ifPresent(u -> parceiros.put(u.getId(), u));
        }
        for (Long id : ultimaPorPessoa.keySet()) {
            if (!parceiros.containsKey(id)) {
                usuarios.findById(id).ifPresent(u -> parceiros.put(u.getId(), u));
            }
        }
        List<Conversa> dePessoas = new ArrayList<>();
        for (Usuario u : parceiros.values()) {
            dePessoas.add(new Conversa(Tipo.PESSOA, u.getId(), u.getNome(), inicial(u.getNome()), u.getFotoUrl(),
                    ultimas.get(ultimaPorPessoa.get(u.getId())), naoLidasPessoa.getOrDefault(u.getId(), 0L)));
        }

        return new Painel(ordenar(deProjetos), ordenar(dePessoas));
    }

    /** Total de mensagens não lidas, para o número no menu. */
    @Transactional(readOnly = true)
    public long totalNaoLidas(String emailLogado) {
        Optional<Usuario> eu = usuarios.findByEmail(emailLogado);
        if (eu.isEmpty()) {
            return 0;
        }
        long total = soma(mensagens.naoLidasPessoais(eu.get().getId()));
        List<Long> projetoIds = projetos.listarDoUsuario(emailLogado).stream().map(Projeto::getId).toList();
        if (!projetoIds.isEmpty()) {
            total += soma(mensagens.naoLidasPorProjeto(projetoIds, eu.get().getId()));
        }
        return total;
    }

    // ---------- chat do projeto ----------

    /** Abre o chat do projeto e marca tudo como lido. 404 para quem não participa. */
    public Tela abrirProjeto(Long projetoId, String emailLogado) {
        Projeto projeto = projetos.buscar(projetoId, emailLogado);
        Usuario eu = usuario(emailLogado);
        List<Mensagem> lista = cronologica(mensagens.doProjeto(projetoId, 0L, PageRequest.of(0, LIMITE)));
        marcarLidaProjeto(eu, projetoId, lista);
        int pessoasNaEquipe = (int) projeto.getParticipacoes().stream().map(pa -> pa.getUsuario().getId()).distinct().count();
        Conversa c = new Conversa(Tipo.PROJETO, projeto.getId(), projeto.getNome(), inicial(projeto.getNome()), null, null, 0);
        String detalhe = pessoasNaEquipe == 1 ? "Só você tem acesso por enquanto"
                : pessoasNaEquipe + " pessoas com acesso leem este chat";
        return new Tela(c, detalhe, lista, eu.getId(), true, ultimoId(lista));
    }

    public void enviarProjeto(Long projetoId, String texto, String emailLogado) {
        Projeto projeto = projetos.buscar(projetoId, emailLogado);
        mensagens.save(Mensagem.noProjeto(projeto, usuario(emailLogado), validar(texto), agora()));
    }

    /** Mensagens que chegaram depois de um id (para a página se atualizar sozinha). */
    public List<Mensagem> novasDoProjeto(Long projetoId, Long depois, String emailLogado) {
        projetos.buscar(projetoId, emailLogado);
        List<Mensagem> lista = cronologica(mensagens.doProjeto(projetoId, depois == null ? 0L : depois, PageRequest.of(0, LIMITE)));
        marcarLidaProjeto(usuario(emailLogado), projetoId, lista);
        return lista;
    }

    // ---------- chat pessoal ----------

    /** Abre a conversa com outra pessoa. Só existe para quem divide projeto comigo ou já conversou comigo. */
    public Tela abrirPessoa(Long pessoaId, String emailLogado) {
        Usuario eu = usuario(emailLogado);
        Usuario outra = parceiro(eu, pessoaId);
        boolean colega = ehColega(pessoaId, emailLogado);
        List<Mensagem> lista = cronologica(mensagens.entre(eu.getId(), outra.getId(), 0L, PageRequest.of(0, LIMITE)));
        if (!colega && lista.isEmpty()) {
            throw naoEncontrada();
        }
        marcarLidaPessoa(eu, outra.getId(), lista);
        Conversa c = new Conversa(Tipo.PESSOA, outra.getId(), outra.getNome(), inicial(outra.getNome()),
                outra.getFotoUrl(), null, 0);
        String detalhe = colega ? "Conversa particular: só vocês dois leem"
                : "Vocês não dividem mais nenhum projeto: a conversa fica só para leitura";
        return new Tela(c, detalhe, lista, eu.getId(), colega, ultimoId(lista));
    }

    public void enviarPessoa(Long pessoaId, String texto, String emailLogado) {
        Usuario eu = usuario(emailLogado);
        Usuario outra = parceiro(eu, pessoaId);
        if (!ehColega(pessoaId, emailLogado)) {
            throw new RegraDeNegocioException("Você só pode escrever para quem divide algum projeto com você.");
        }
        mensagens.save(Mensagem.pessoal(eu, outra, validar(texto), agora()));
    }

    public List<Mensagem> novasComPessoa(Long pessoaId, Long depois, String emailLogado) {
        Usuario eu = usuario(emailLogado);
        Usuario outra = parceiro(eu, pessoaId);
        List<Mensagem> lista = cronologica(mensagens.entre(eu.getId(), outra.getId(), depois == null ? 0L : depois,
                PageRequest.of(0, LIMITE)));
        marcarLidaPessoa(eu, outra.getId(), lista);
        return lista;
    }

    // ---------- apoio ----------

    private Usuario parceiro(Usuario eu, Long pessoaId) {
        if (pessoaId == null || pessoaId.equals(eu.getId())) {
            throw naoEncontrada();
        }
        return usuarios.findById(pessoaId).orElseThrow(this::naoEncontrada);
    }

    private boolean ehColega(Long pessoaId, String emailLogado) {
        return pessoas.listarColegas(emailLogado).stream().anyMatch(c -> c.id().equals(pessoaId));
    }

    private static String validar(String texto) {
        String limpo = texto == null ? "" : texto.strip();
        if (limpo.isEmpty()) {
            throw new RegraDeNegocioException("Escreva a mensagem antes de enviar.");
        }
        if (limpo.length() > Mensagem.TAMANHO_MAXIMO) {
            throw new RegraDeNegocioException("A mensagem passou de " + Mensagem.TAMANHO_MAXIMO + " caracteres.");
        }
        return limpo;
    }

    private void marcarLidaProjeto(Usuario eu, Long projetoId, List<Mensagem> lista) {
        if (lista.isEmpty()) {
            return;
        }
        LeituraChat l = leituras.findFirstByUsuarioIdAndProjetoId(eu.getId(), projetoId)
                .orElseGet(() -> leituras.save(new LeituraChat(eu.getId(), projetoId, null)));
        l.leuAte(ultimoId(lista));
    }

    private void marcarLidaPessoa(Usuario eu, Long parceiroId, List<Mensagem> lista) {
        if (lista.isEmpty()) {
            return;
        }
        LeituraChat l = leituras.findFirstByUsuarioIdAndParceiroId(eu.getId(), parceiroId)
                .orElseGet(() -> leituras.save(new LeituraChat(eu.getId(), null, parceiroId)));
        l.leuAte(ultimoId(lista));
    }

    private static List<Mensagem> cronologica(List<Mensagem> maisNovasPrimeiro) {
        List<Mensagem> lista = new ArrayList<>(maisNovasPrimeiro);
        Collections.reverse(lista);
        return lista;
    }

    private static Long ultimoId(List<Mensagem> lista) {
        return lista.isEmpty() ? 0L : lista.get(lista.size() - 1).getId();
    }

    /** Conversa com a mensagem mais recente primeiro; as sem mensagem vão para o fim, por nome. */
    private static List<Conversa> ordenar(List<Conversa> lista) {
        return lista.stream().sorted(Comparator
                .comparing((Conversa c) -> c.ultima() == null ? Long.MIN_VALUE : c.ultima().getId(), Comparator.reverseOrder())
                .thenComparing(c -> c.nome().toLowerCase())).toList();
    }

    private static Map<Long, Long> mapa(List<Object[]> linhas) {
        Map<Long, Long> m = new HashMap<>();
        for (Object[] l : linhas) {
            m.put(((Number) l[0]).longValue(), ((Number) l[1]).longValue());
        }
        return m;
    }

    private static long soma(List<Object[]> linhas) {
        return linhas.stream().mapToLong(l -> ((Number) l[1]).longValue()).sum();
    }

    private static String inicial(String nome) {
        return nome == null || nome.isBlank() ? "?" : nome.strip().substring(0, 1).toUpperCase();
    }

    private LocalDateTime agora() {
        return LocalDateTime.now(relogio);
    }

    private Usuario usuario(String email) {
        return usuarios.findByEmail(email).orElseThrow();
    }

    private ResponseStatusException naoEncontrada() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Conversa não encontrada.");
    }
}
