package br.edu.aesa.sgc.historico;

import br.edu.aesa.sgc.projeto.Projeto;
import br.edu.aesa.sgc.usuario.Usuario;
import jakarta.persistence.*;

import java.time.LocalDateTime;

/** Um fato registrado no histórico (ex.: "Ana adicionou Bruno como Gerente"). */
@Entity
@Table(name = "eventos")
public class Evento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "projeto_id")
    private Projeto projeto;

    @ManyToOne(optional = false)
    @JoinColumn(name = "autor_id")
    private Usuario autor;

    @Column(nullable = false, length = 400)
    private String descricao;

    @Column(nullable = false)
    private LocalDateTime quando;

    /** Eventos restritos (ex.: sobre documentos pessoais) só aparecem para gestores e para o próprio autor. */
    @Column(nullable = false)
    private boolean restrito;

    protected Evento() {
        // exigido pelo JPA
    }

    public Evento(Projeto projeto, Usuario autor, String descricao, LocalDateTime quando, boolean restrito) {
        this.projeto = projeto;
        this.autor = autor;
        this.descricao = descricao.length() > 400 ? descricao.substring(0, 400) : descricao;
        this.quando = quando;
        this.restrito = restrito;
    }

    public Long getId() { return id; }
    public Projeto getProjeto() { return projeto; }
    public Usuario getAutor() { return autor; }
    public String getDescricao() { return descricao; }
    public LocalDateTime getQuando() { return quando; }
    public boolean isRestrito() { return restrito; }
}
