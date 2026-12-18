package br.edu.aesa.sgc.historico;

import br.edu.aesa.sgc.projeto.ArquivamentoRepository;
import br.edu.aesa.sgc.projeto.Participacao;
import br.edu.aesa.sgc.projeto.ParticipacaoRepository;
import br.edu.aesa.sgc.projeto.Papel;
import br.edu.aesa.sgc.projeto.Projeto;
import br.edu.aesa.sgc.projeto.ProjetoNaoEncontradoException;
import br.edu.aesa.sgc.projeto.ProjetoRepository;
import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/** Registra e lista o histórico de acontecimentos dos projetos. */
@Service
@Transactional
public class HistoricoService {

    static final int LIMITE = 100;
    /** Quantos registros a página de um projeto mostra de cada vez ("Mostrar mais" soma outro tanto). */
    public static final int POR_PAGINA = 50;
    /** Teto de leitura por projeto (para contar por assunto sem pesar). */
    static final int TETO_PROJETO = 2000;

    /** Um dia do histórico de um projeto, com os registros daquele dia. */
    public record Dia(LocalDate data, List<Evento> eventos) { }

    /** O histórico de um projeto, já filtrado e cortado na página pedida. */
    public record DoProjeto(Projeto projeto, Assunto filtro, List<Dia> dias, Map<Assunto, Long> porAssunto,
                            long total, long filtrados, int mostrando, boolean temMais, LocalDateTime arquivadoEm) { }

    /** Linha da escolha de projeto: quantos registros eu vejo e quando foi o último. */
    public record ResumoProjeto(Projeto projeto, long registros, LocalDateTime ultimo, LocalDateTime arquivadoEm) {
        public boolean arquivado() { return arquivadoEm != null; }
    }

    private final EventoRepository eventos;
    private final UsuarioRepository usuarios;
    private final ParticipacaoRepository participacoes;
    private final ProjetoRepository projetos;
    private final ArquivamentoRepository arquivamentos;
    private final Clock relogio;

    public HistoricoService(EventoRepository eventos, UsuarioRepository usuarios, ParticipacaoRepository participacoes,
                            ProjetoRepository projetos, ArquivamentoRepository arquivamentos, Clock relogio) {
        this.arquivamentos = arquivamentos;
        this.eventos = eventos;
        this.projetos = projetos;
        this.usuarios = usuarios;
        this.participacoes = participacoes;
        this.relogio = relogio;
    }

    /**
     * Registra um fato, escrevendo o nome do autor na frente (ex.: "Ana" + "criou o projeto").
     * Participa da transação de quem chamou: se a ação falhar, o registro também some.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(Projeto projeto, String emailAutor, String acao, Visibilidade visibilidade) {
        Usuario autor = usuarios.findByEmail(emailAutor).orElseThrow();
        Evento evento = new Evento(projeto, autor, autor.getNome() + " " + acao, LocalDateTime.now(relogio), visibilidade);
        evento.definirAssunto(Assunto.deduzir(acao));   // pelo texto da ação, sem o nome de quem fez
        eventos.save(evento);
    }

    /** Atalho: restrito = só gestores e o autor; senão toda a equipe. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(Projeto projeto, String emailAutor, String acao, boolean restrito) {
        registrar(projeto, emailAutor, acao, restrito ? Visibilidade.GESTORES : Visibilidade.TODOS);
    }

    @Transactional(readOnly = true)
    public List<Evento> recentes(String emailLogado) {
        Usuario eu = usuarios.findByEmail(emailLogado).orElseThrow();
        Set<Long> todos = new HashSet<>();
        Set<Long> gestor = new HashSet<>();
        for (Participacao pa : participacoes.findDoUsuario(eu.getId())) {
            todos.add(pa.getProjeto().getId());
            if (pa.getPapel() == Papel.CRIADOR || pa.getPapel() == Papel.GERENTE) {
                gestor.add(pa.getProjeto().getId());
            }
        }
        if (todos.isEmpty()) {
            return List.of();
        }
        gestor.add(-1L); // evita lista vazia na consulta
        return eventos.visiveis(todos, gestor, eu.getId(), Visibilidade.TODOS, Visibilidade.GESTORES,
                PageRequest.of(0, LIMITE));
    }

    /**
     * Histórico de um projeto (404 se a pessoa não participa dele), do mais novo para o mais velho,
     * agrupado por dia. Filtra por assunto e mostra até {@code quantos} registros.
     */
    @Transactional(readOnly = true)
    public DoProjeto doProjeto(Long projetoId, String emailLogado, Assunto filtro, int quantos) {
        Usuario eu = usuarios.findByEmail(emailLogado).orElseThrow();
        Projeto projeto = projetos.findVisivel(projetoId, eu.getId()).orElseThrow(ProjetoNaoEncontradoException::new);
        List<Evento> todos = eventos.visiveisDoProjeto(projetoId, projeto.ehGestor(eu.getId()), eu.getId(),
                Visibilidade.TODOS, Visibilidade.GESTORES, PageRequest.of(0, TETO_PROJETO));

        Map<Assunto, Long> porAssunto = new EnumMap<>(Assunto.class);
        todos.forEach(e -> porAssunto.merge(e.getAssunto(), 1L, Long::sum));
        List<Evento> filtrados = filtro == null ? todos : todos.stream().filter(e -> e.getAssunto() == filtro).toList();

        int limite = Math.max(POR_PAGINA, Math.min(quantos, TETO_PROJETO));
        List<Evento> pagina = filtrados.subList(0, Math.min(limite, filtrados.size()));
        Map<LocalDate, List<Evento>> porDia = new LinkedHashMap<>();
        pagina.forEach(e -> porDia.computeIfAbsent(e.getQuando().toLocalDate(), d -> new ArrayList<>()).add(e));
        List<Dia> dias = porDia.entrySet().stream().map(d -> new Dia(d.getKey(), d.getValue())).toList();

        return new DoProjeto(projeto, filtro, dias, porAssunto, todos.size(), filtrados.size(), pagina.size(),
                filtrados.size() > pagina.size(),
                arquivamentos.findByProjetoIdAndUsuarioId(projetoId, eu.getId()).map(a -> a.getArquivadoEm()).orElse(null));
    }

    /** Para a página de escolha: cada projeto meu com quantos registros vejo e a data do último. */
    @Transactional(readOnly = true)
    public List<ResumoProjeto> resumoPorProjeto(String emailLogado) {
        Usuario eu = usuarios.findByEmail(emailLogado).orElseThrow();
        List<Projeto> meus = projetos.findDoUsuario(eu.getId());
        if (meus.isEmpty()) {
            return List.of();
        }
        Set<Long> ids = meus.stream().map(Projeto::getId).collect(Collectors.toSet());
        Set<Long> gestor = meus.stream().filter(p -> p.ehGestor(eu.getId())).map(Projeto::getId)
                .collect(Collectors.toCollection(HashSet::new));
        gestor.add(-1L); // evita lista vazia na consulta
        Map<Long, List<Evento>> porProjeto = eventos.visiveis(ids, gestor, eu.getId(), Visibilidade.TODOS,
                        Visibilidade.GESTORES, PageRequest.of(0, TETO_PROJETO * 5))
                .stream().collect(Collectors.groupingBy(e -> e.getProjeto().getId()));
        Map<Long, LocalDateTime> arquivados = arquivamentos.mapaDoUsuario(eu.getId());
        List<ResumoProjeto> lista = new ArrayList<>();
        for (Projeto p : meus) {
            List<Evento> dele = porProjeto.getOrDefault(p.getId(), List.of());
            lista.add(new ResumoProjeto(p, dele.size(), dele.isEmpty() ? null : dele.getFirst().getQuando(),
                    arquivados.get(p.getId())));
        }
        lista.sort(Comparator.comparing(ResumoProjeto::ultimo, Comparator.nullsLast(Comparator.reverseOrder())));
        return lista;
    }
}
