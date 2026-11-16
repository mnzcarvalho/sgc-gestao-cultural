package br.edu.aesa.sgc.projeto;

import br.edu.aesa.sgc.usuario.Usuario;
import jakarta.persistence.*;

/**
 * Liga uma pessoa a um projeto com um papel.
 * A restrição única impede repetir o mesmo papel, mas permite papéis diferentes
 * para a mesma pessoa no mesmo projeto.
 */
@Entity
@Table(name = "participacoes",
        uniqueConstraints = @UniqueConstraint(columnNames = {"projeto_id", "usuario_id", "papel"}))
public class Participacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "projeto_id")
    private Projeto projeto;

    @ManyToOne(optional = false)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Papel papel;

    protected Participacao() {
        // exigido pelo JPA
    }

    Participacao(Projeto projeto, Usuario usuario, Papel papel) {
        this.projeto = projeto;
        this.usuario = usuario;
        this.papel = papel;
    }

    public Long getId() { return id; }
    public Projeto getProjeto() { return projeto; }
    public Usuario getUsuario() { return usuario; }
    public Papel getPapel() { return papel; }
}
