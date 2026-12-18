package br.edu.aesa.sgc.tarefa;

import br.edu.aesa.sgc.historico.HistoricoService;
import br.edu.aesa.sgc.historico.Visibilidade;
import br.edu.aesa.sgc.projeto.*;
import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Quadro de tarefas do projeto. Toda a equipe com login vê e move as tarefas (o quadro é colaborativo).
 * Criar, editar, mover e excluir: o criador e os gerentes do projeto. Os colaboradores só acompanham.
 * Pessoas da agenda particular só aparecem como responsáveis para quem as cadastrou.
 */
@Service
@Transactional
public class TarefaService {

    /** Uma tarefa como aparece para quem está vendo. */
    public record Cartao(Tarefa tarefa, String responsavel, boolean atrasada, boolean podeEditar) { }

    public record Coluna(StatusTarefa status, List<Cartao> cartoes) { }

    public record Quadro(Projeto projeto, List<Coluna> colunas, Progresso progresso, List<Integrante> responsaveis,
                         boolean gestor) { }

    /** Feitas sobre o total. Projeto sem tarefas fica com 0 de 0. */
    public record Progresso(long feitas, long total) {
        public static final Progresso VAZIO = new Progresso(0, 0);

        public int percentual() {
            return total == 0 ? 0 : (int) Math.round(feitas * 100.0 / total);
        }

        public long abertas() {
            return total - feitas;
        }
    }

    public record Form(String titulo, String descricao, Long responsavelId, LocalDate prazo, StatusTarefa status) { }

    static final int MAX_TITULO = 160;
    static final int MAX_DESCRICAO = 1000;

    private final TarefaRepository tarefas;
    private final ProjetoService projetos;
    private final IntegranteRepository integrantes;
    private final UsuarioRepository usuarios;
    private final HistoricoService historico;
    private final Clock relogio;

    public TarefaService(TarefaRepository tarefas, ProjetoService projetos, IntegranteRepository integrantes,
                         UsuarioRepository usuarios, HistoricoService historico, Clock relogio) {
        this.tarefas = tarefas;
        this.projetos = projetos;
        this.integrantes = integrantes;
        this.usuarios = usuarios;
        this.historico = historico;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public Quadro quadro(Long projetoId, String emailLogado) {
        Projeto projeto = projetos.buscar(projetoId, emailLogado);
        Long eu = usuario(emailLogado).getId();
        boolean gestor = projeto.ehGestor(eu);   // criador e gerentes montam o quadro
        LocalDate hoje = LocalDate.now(relogio);

        Map<StatusTarefa, List<Cartao>> porStatus = new EnumMap<>(StatusTarefa.class);
        for (StatusTarefa s : StatusTarefa.values()) {
            porStatus.put(s, new ArrayList<>());
        }
        long feitas = 0;
        List<Tarefa> todas = tarefas.doProjeto(projetoId);
        for (Tarefa t : todas) {
            String nome = t.responsavelVisivelPara(eu) ? t.getResponsavel().getNome()
                    : t.getResponsavel() != null ? "Pessoa da agenda de outra pessoa" : null;
            porStatus.get(t.getStatus()).add(new Cartao(t, nome, t.atrasada(hoje), podeEditar(t, eu, gestor)));
            if (t.getStatus() == StatusTarefa.FEITO) {
                feitas++;
            }
        }
        List<Coluna> colunas = Arrays.stream(StatusTarefa.values()).map(s -> new Coluna(s, porStatus.get(s))).toList();
        return new Quadro(projeto, colunas, new Progresso(feitas, todas.size()), responsaveisPossiveis(projetoId, eu), gestor);
    }

    public Tarefa criar(Long projetoId, Form form, String emailLogado) {
        Projeto projeto = projetos.buscar(projetoId, emailLogado);
        Usuario eu = usuario(emailLogado);
        if (!projeto.ehGestor(eu.getId())) {
            throw new SemPermissaoException("Só o proprietário e os gestores do projeto criam tarefas.");
        }
        String titulo = titulo(form.titulo());
        StatusTarefa status = form.status() == null ? StatusTarefa.A_FAZER : form.status();
        int fim = tarefas.findByProjetoIdAndStatusOrderByPosicaoAscIdAsc(projetoId, status).size();
        Tarefa nova = tarefas.save(new Tarefa(projeto, eu, titulo, descricao(form.descricao()),
                responsavel(projetoId, form.responsavelId(), eu.getId()), form.prazo(), status, fim,
                LocalDateTime.now(relogio)));
        historico.registrar(projeto, emailLogado, "criou a tarefa \"" + titulo + "\"", Visibilidade.TODOS);
        return nova;
    }

    @Transactional(readOnly = true)
    public Tarefa paraEdicao(Long tarefaId, String emailLogado) {
        return editavel(tarefaId, emailLogado);
    }

    @Transactional(readOnly = true)
    public List<Integrante> responsaveisPossiveis(Long projetoId, String emailLogado) {
        projetos.buscar(projetoId, emailLogado);
        return responsaveisPossiveis(projetoId, usuario(emailLogado).getId());
    }

    public Tarefa editar(Long tarefaId, Form form, String emailLogado) {
        Tarefa t = editavel(tarefaId, emailLogado);
        Long eu = usuario(emailLogado).getId();
        Integrante novoResponsavel = responsavel(t.getProjeto().getId(), form.responsavelId(), eu);
        // um responsável que esta pessoa não enxerga (agenda de outra pessoa) é mantido como estava
        if (form.responsavelId() == null && t.getResponsavel() != null && !t.responsavelVisivelPara(eu)) {
            novoResponsavel = t.getResponsavel();
        }
        t.alterar(titulo(form.titulo()), descricao(form.descricao()), novoResponsavel, form.prazo());
        if (form.status() != null && form.status() != t.getStatus()) {
            mover(t, form.status(), Integer.MAX_VALUE);
        }
        historico.registrar(t.getProjeto(), emailLogado, "editou a tarefa \"" + t.getTitulo() + "\"", Visibilidade.TODOS);
        return t;
    }

    /**
     * Move a tarefa para uma coluna e posição (a posição conta a partir de 0 dentro da coluna).
     * Renumera as duas colunas envolvidas, então a ordem fica sempre 0, 1, 2...
     */
    public Tarefa mover(Long tarefaId, StatusTarefa status, Integer posicao, String emailLogado) {
        editavel(tarefaId, emailLogado);
        Tarefa t = tarefas.findById(tarefaId).orElseThrow(ProjetoNaoEncontradoException::new);
        if (status == null) {
            throw new RegraDeNegocioException("Escolha a coluna de destino.");
        }
        StatusTarefa antes = t.getStatus();
        mover(t, status, posicao == null ? Integer.MAX_VALUE : posicao);
        if (antes != status) {
            historico.registrar(t.getProjeto(), emailLogado,
                    "moveu a tarefa \"" + t.getTitulo() + "\" para " + status.getRotulo(), Visibilidade.TODOS);
        }
        return t;
    }

    public Long excluir(Long tarefaId, String emailLogado) {
        Tarefa t = editavel(tarefaId, emailLogado);
        Long projetoId = t.getProjeto().getId();
        StatusTarefa status = t.getStatus();
        historico.registrar(t.getProjeto(), emailLogado, "excluiu a tarefa \"" + t.getTitulo() + "\"", Visibilidade.TODOS);
        tarefas.delete(t);
        tarefas.flush();
        renumerar(tarefas.findByProjetoIdAndStatusOrderByPosicaoAscIdAsc(projetoId, status));
        return projetoId;
    }

    /** Progresso de vários projetos de uma vez (para as listas de projetos). */
    @Transactional(readOnly = true)
    public Map<Long, Progresso> progressos(Collection<Long> projetoIds) {
        Map<Long, long[]> conta = new HashMap<>();
        if (projetoIds.isEmpty()) {
            return Map.of();
        }
        for (Object[] linha : tarefas.contagemPorStatus(projetoIds)) {
            long[] c = conta.computeIfAbsent((Long) linha[0], k -> new long[2]);
            long n = ((Number) linha[2]).longValue();
            c[1] += n;
            if (linha[1] == StatusTarefa.FEITO) {
                c[0] += n;
            }
        }
        Map<Long, Progresso> resultado = new HashMap<>();
        for (Long id : projetoIds) {
            long[] c = conta.get(id);
            resultado.put(id, c == null ? Progresso.VAZIO : new Progresso(c[0], c[1]));
        }
        return resultado;
    }

    // ---------- apoio ----------

    private void mover(Tarefa t, StatusTarefa destino, int posicao) {
        Long projetoId = t.getProjeto().getId();
        StatusTarefa origem = t.getStatus();
        LocalDateTime agora = LocalDateTime.now(relogio);

        List<Tarefa> colunaDestino = new ArrayList<>(
                tarefas.findByProjetoIdAndStatusOrderByPosicaoAscIdAsc(projetoId, destino));
        colunaDestino.removeIf(x -> x.getId().equals(t.getId()));
        int indice = Math.max(0, Math.min(posicao, colunaDestino.size()));
        colunaDestino.add(indice, t);
        t.mover(destino, indice, agora);
        renumerar(colunaDestino);

        if (origem != destino) {
            List<Tarefa> colunaOrigem = new ArrayList<>(
                    tarefas.findByProjetoIdAndStatusOrderByPosicaoAscIdAsc(projetoId, origem));
            colunaOrigem.removeIf(x -> x.getId().equals(t.getId()));
            renumerar(colunaOrigem);
        }
    }

    private static void renumerar(List<Tarefa> coluna) {
        for (int i = 0; i < coluna.size(); i++) {
            coluna.get(i).posicionar(i);
        }
    }

    /** Quem pode ser responsável: pessoas com login da equipe e os contatos da agenda de quem está vendo. */
    private List<Integrante> responsaveisPossiveis(Long projetoId, Long eu) {
        return integrantes.doProjeto(projetoId).stream().filter(i -> i.temLogin() || i.ehContatoDe(eu)).toList();
    }

    private Integrante responsavel(Long projetoId, Long integranteId, Long eu) {
        if (integranteId == null) {
            return null;
        }
        return responsaveisPossiveis(projetoId, eu).stream().filter(i -> i.getId().equals(integranteId)).findFirst()
                .orElseThrow(() -> new RegraDeNegocioException("Escolha um responsável da equipe deste projeto."));
    }

    private Tarefa editavel(Long tarefaId, String emailLogado) {
        Tarefa t = tarefas.findById(tarefaId).orElseThrow(ProjetoNaoEncontradoException::new);
        Projeto projeto = projetos.buscar(t.getProjeto().getId(), emailLogado);
        Long eu = usuario(emailLogado).getId();
        if (!podeEditar(t, eu, projeto.ehGestor(eu))) {
            throw new SemPermissaoException("Só o proprietário e os gestores do projeto mexem nas tarefas.");
        }
        return t;
    }

    private static boolean podeEditar(Tarefa t, Long eu, boolean gestor) {
        return gestor;
    }

    private static String titulo(String texto) {
        String t = texto == null ? "" : texto.trim();
        if (t.isEmpty()) {
            throw new RegraDeNegocioException("Escreva o título da tarefa.");
        }
        if (t.length() > MAX_TITULO) {
            throw new RegraDeNegocioException("O título pode ter até " + MAX_TITULO + " caracteres.");
        }
        return t;
    }

    private static String descricao(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String d = texto.trim();
        if (d.length() > MAX_DESCRICAO) {
            throw new RegraDeNegocioException("A descrição pode ter até " + MAX_DESCRICAO + " caracteres.");
        }
        return d;
    }

    private Usuario usuario(String email) {
        return usuarios.findByEmail(email).orElseThrow();
    }
}
