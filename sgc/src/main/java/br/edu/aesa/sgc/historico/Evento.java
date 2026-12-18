package br.edu.aesa.sgc.historico;

import br.edu.aesa.sgc.projeto.Projeto;
import br.edu.aesa.sgc.usuario.Usuario;
import jakarta.persistence.*;

import java.time.LocalDateTime;

/** Um fato registrado no histórico (ex.: "Ana adicionou Bruno como Gerente"). */
@Entity
@Table(name = "eventos")
public class Evento {

    static final int TAMANHO_DESCRICAO = 400;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "projeto_id")
    private Projeto projeto;

    @ManyToOne(optional = false)
    @JoinColumn(name = "autor_id")
    private Usuario autor;

    @Column(nullable = false, length = TAMANHO_DESCRICAO)
    private String descricao;

    @Column(nullable = false)
    private LocalDateTime quando;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Visibilidade visibilidade;

    /** Nulo nos registros antigos; aí o assunto é deduzido do texto. */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Assunto assunto;

    protected Evento() {
        // exigido pelo JPA
    }

    public Evento(Projeto projeto, Usuario autor, String descricao, LocalDateTime quando, Visibilidade visibilidade) {
        this.projeto = projeto;
        this.autor = autor;
        this.descricao = descricao.length() > TAMANHO_DESCRICAO ? descricao.substring(0, TAMANHO_DESCRICAO) : descricao;
        this.quando = quando;
        this.visibilidade = visibilidade;
        this.assunto = Assunto.deduzir(this.descricao);
    }

    void definirAssunto(Assunto assunto) {
        this.assunto = assunto;
    }

    public Long getId() { return id; }
    public Projeto getProjeto() { return projeto; }
    public Usuario getAutor() { return autor; }
    public String getDescricao() { return descricao; }
    public LocalDateTime getQuando() { return quando; }
    public Visibilidade getVisibilidade() { return visibilidade; }
    public Assunto getAssunto() { return assunto != null ? assunto : Assunto.deduzir(descricao); }
    public boolean isRestrito() { return visibilidade != Visibilidade.TODOS; }
}
