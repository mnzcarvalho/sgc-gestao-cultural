package br.edu.aesa.sgc.usuario;

import jakarta.persistence.*;

import java.time.Instant;

/**
 * Um navegador onde a pessoa marcou "Manter-me conectado".
 * O cookie leva "série:token"; a série identifica o navegador e o token muda a cada uso.
 * Se alguém usar um token antigo (cookie roubado e reaproveitado), o Spring percebe e apaga todos os logins lembrados da pessoa.
 */
@Entity
@Table(name = "logins_lembrados")
public class LoginLembrado {

    @Id
    @Column(length = 64)
    private String serie;

    @Column(nullable = false, length = 160)
    private String email;

    @Column(nullable = false, length = 64)
    private String token;

    @Column(nullable = false)
    private Instant ultimoUso;

    protected LoginLembrado() {
        // exigido pelo JPA
    }

    public LoginLembrado(String serie, String email, String token, Instant ultimoUso) {
        this.serie = serie;
        this.email = email;
        this.token = token;
        this.ultimoUso = ultimoUso;
    }

    void renovar(String novoToken, Instant quando) {
        this.token = novoToken;
        this.ultimoUso = quando;
    }

    public String getSerie() { return serie; }
    public String getEmail() { return email; }
    public String getToken() { return token; }
    public Instant getUltimoUso() { return ultimoUso; }
}
