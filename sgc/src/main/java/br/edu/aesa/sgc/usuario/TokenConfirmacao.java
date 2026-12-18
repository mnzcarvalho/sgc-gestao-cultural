package br.edu.aesa.sgc.usuario;

import jakarta.persistence.*;

import java.time.Instant;

/**
 * Pedido de confirmação de e-mail. O banco guarda só o hash (SHA-256) do token: quem ler a tabela
 * não consegue montar o link. O token em si só existe no e-mail enviado à pessoa.
 */
@Entity
@Table(name = "tokens_confirmacao")
public class TokenConfirmacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Usuario usuario;

    @Column(nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(nullable = false)
    private Instant criadoEm;

    @Column(nullable = false)
    private Instant expiraEm;

    protected TokenConfirmacao() {
        // exigido pelo JPA
    }

    public TokenConfirmacao(Usuario usuario, String tokenHash, Instant criadoEm, Instant expiraEm) {
        this.usuario = usuario;
        this.tokenHash = tokenHash;
        this.criadoEm = criadoEm;
        this.expiraEm = expiraEm;
    }

    public boolean expirado(Instant agora) {
        return !agora.isBefore(expiraEm);
    }

    public Long getId() { return id; }
    public Usuario getUsuario() { return usuario; }
    public String getTokenHash() { return tokenHash; }
    public Instant getCriadoEm() { return criadoEm; }
    public Instant getExpiraEm() { return expiraEm; }
}
