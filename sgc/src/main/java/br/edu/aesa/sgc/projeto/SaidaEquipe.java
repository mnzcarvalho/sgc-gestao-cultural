package br.edu.aesa.sgc.projeto;

import br.edu.aesa.sgc.contato.Contato;
import br.edu.aesa.sgc.usuario.Usuario;
import jakarta.persistence.*;

import java.time.LocalDate;

/**
 * Registro de que uma pessoa saiu da equipe de um projeto: alguém da agenda tirado da equipe,
 * ou uma pessoa com login que perdeu o último papel no projeto. Serve para a página da pessoa
 * mostrar os projetos de que ela "já participou".
 */
@Entity
@Table(name = "saidas_equipe")
public class SaidaEquipe {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Projeto projeto;

    /** Pessoa da agenda (sem login). Nulo quando quem saiu tem login. */
    @ManyToOne(fetch = FetchType.LAZY)
    private Contato contato;

    /** Pessoa com login. Nulo quando quem saiu é da agenda. */
    @ManyToOne(fetch = FetchType.LAZY)
    private Usuario usuario;

    @Column(nullable = false)
    private LocalDate saiuEm;

    protected SaidaEquipe() {
        // exigido pelo JPA
    }

    public static SaidaEquipe deContato(Projeto projeto, Contato contato, LocalDate quando) {
        SaidaEquipe s = new SaidaEquipe();
        s.projeto = projeto;
        s.contato = contato;
        s.saiuEm = quando;
        return s;
    }

    public static SaidaEquipe deUsuario(Projeto projeto, Usuario usuario, LocalDate quando) {
        SaidaEquipe s = new SaidaEquipe();
        s.projeto = projeto;
        s.usuario = usuario;
        s.saiuEm = quando;
        return s;
    }

    public Long getId() { return id; }
    public Projeto getProjeto() { return projeto; }
    public Contato getContato() { return contato; }
    public Usuario getUsuario() { return usuario; }
    public LocalDate getSaiuEm() { return saiuEm; }
}
