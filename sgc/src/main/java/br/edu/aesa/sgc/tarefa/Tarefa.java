package br.edu.aesa.sgc.tarefa;

import br.edu.aesa.sgc.projeto.Integrante;
import br.edu.aesa.sgc.projeto.Projeto;
import br.edu.aesa.sgc.usuario.Usuario;
import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Uma tarefa do quadro do projeto. Fica numa coluna (status) e numa posição dentro dela,
 * para que a ordem escolhida ao arrastar seja guardada.
 */
@Entity
@Table(name = "tarefas", indexes = @Index(name = "idx_tarefas_projeto", columnList = "projeto_id, status, posicao"))
public class Tarefa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "projeto_id")
    private Projeto projeto;

    @Column(nullable = false, length = 160)
    private String titulo;

    @Column(length = 1000)
    private String descricao;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusTarefa status = StatusTarefa.A_FAZER;

    @Column(nullable = false)
    private int posicao;

    /** Quem cuida da tarefa (alguém da equipe). Opcional. */
    @ManyToOne
    @JoinColumn(name = "responsavel_id")
    private Integrante responsavel;

    private LocalDate prazo;

    @ManyToOne(optional = false)
    @JoinColumn(name = "autor_id")
    private Usuario autor;

    @Column(nullable = false)
    private LocalDateTime criadaEm;

    private LocalDateTime concluidaEm;

    protected Tarefa() {
        // exigido pelo JPA
    }

    public Tarefa(Projeto projeto, Usuario autor, String titulo, String descricao, Integrante responsavel,
                  LocalDate prazo, StatusTarefa status, int posicao, LocalDateTime agora) {
        this.projeto = projeto;
        this.autor = autor;
        this.criadaEm = agora;
        alterar(titulo, descricao, responsavel, prazo);
        mover(status, posicao, agora);
    }

    public void alterar(String titulo, String descricao, Integrante responsavel, LocalDate prazo) {
        this.titulo = titulo;
        this.descricao = descricao;
        this.responsavel = responsavel;
        this.prazo = prazo;
    }

    /** Muda de coluna e/ou posição. Marca a data de conclusão ao entrar em FEITO e a apaga ao sair. */
    void mover(StatusTarefa novo, int novaPosicao, LocalDateTime agora) {
        if (novo != StatusTarefa.FEITO) {
            concluidaEm = null;
        } else if (concluidaEm == null) {
            concluidaEm = agora;
        }
        this.status = novo;
        this.posicao = novaPosicao;
    }

    public void soltarResponsavel() {
        this.responsavel = null;
    }

    void posicionar(int novaPosicao) {
        this.posicao = novaPosicao;
    }

    /** O responsável só aparece para quem pode vê-lo (contatos de agenda são privados de quem os cadastrou). */
    public boolean responsavelVisivelPara(Long usuarioId) {
        return responsavel != null && (responsavel.temLogin() || responsavel.ehContatoDe(usuarioId));
    }

    public boolean atrasada(LocalDate hoje) {
        return prazo != null && status != StatusTarefa.FEITO && prazo.isBefore(hoje);
    }

    public Long getId() { return id; }
    public Projeto getProjeto() { return projeto; }
    public String getTitulo() { return titulo; }
    public String getDescricao() { return descricao; }
    public StatusTarefa getStatus() { return status; }
    public int getPosicao() { return posicao; }
    public Integrante getResponsavel() { return responsavel; }
    public LocalDate getPrazo() { return prazo; }
    public Usuario getAutor() { return autor; }
    public LocalDateTime getCriadaEm() { return criadaEm; }
    public LocalDateTime getConcluidaEm() { return concluidaEm; }
}
