package br.edu.aesa.sgc.usuario;

import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** Pessoa cadastrada no sistema. Tem login e pode participar de vários projetos. */
@Entity
@Table(name = "usuarios")
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(length = 120)
    private String nome;

    @Email
    @NotBlank
    @Column(unique = true, length = 160)
    private String email;

    @NotBlank
    @Column(length = 100)
    private String senhaHash;

    protected Usuario() {
        // exigido pelo JPA
    }

    public Usuario(String nome, String email, String senhaHash) {
        this.nome = nome;
        this.email = email;
        this.senhaHash = senhaHash;
    }

    public void alterarNome(String novoNome) {
        this.nome = novoNome;
    }

    public void alterarSenhaHash(String novoHash) {
        this.senhaHash = novoHash;
    }

    public Long getId() { return id; }
    public String getNome() { return nome; }
    public String getEmail() { return email; }
    public String getSenhaHash() { return senhaHash; }
}
