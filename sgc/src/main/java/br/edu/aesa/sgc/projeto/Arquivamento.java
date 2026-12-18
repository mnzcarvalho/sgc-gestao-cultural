package br.edu.aesa.sgc.projeto;

import br.edu.aesa.sgc.usuario.Usuario;
import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Uma pessoa arquivou um projeto para si. Arquivar é pessoal: o projeto some da lista, da Home e dos alertas
 * só de quem arquivou; para o resto da equipe nada muda.
 */
@Entity
@Table(name = "projetos_arquivados",
        uniqueConstraints = @UniqueConstraint(name = "uk_arquivado_projeto_usuario", columnNames = {"projeto_id", "usuario_id"}))
public class Arquivamento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "projeto_id")
    private Projeto projeto;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @Column(nullable = false)
    private LocalDateTime arquivadoEm;

    protected Arquivamento() {
        // exigido pelo JPA
    }

    public Arquivamento(Projeto projeto, Usuario usuario, LocalDateTime arquivadoEm) {
        this.projeto = projeto;
        this.usuario = usuario;
        this.arquivadoEm = arquivadoEm;
    }

    public Long getId() { return id; }
    public Projeto getProjeto() { return projeto; }
    public Usuario getUsuario() { return usuario; }
    public LocalDateTime getArquivadoEm() { return arquivadoEm; }
}
