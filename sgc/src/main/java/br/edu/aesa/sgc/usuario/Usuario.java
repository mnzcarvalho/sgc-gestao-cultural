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

    /** Mini currículo para a ficha técnica dos editais (até 1.000 caracteres). */
    @Column(length = 1000)
    private String miniCurriculo;

    /** Portfólio on-line (site, Instagram, YouTube...). */
    @Column(length = 300)
    private String linkPortfolio;

    /** Nome do arquivo da foto de perfil na pasta do servidor (aleatório). Nulo = mostra a inicial. */
    @Column(length = 60)
    private String foto;

    /**
     * Falso enquanto a pessoa não abrir o link enviado ao e-mail do cadastro; até lá o login é recusado.
     * O padrão do banco é "true" para as contas que já existiam antes da confirmação por e-mail.
     */
    @Column(nullable = false, columnDefinition = "boolean default true not null")
    private boolean emailConfirmado = true;

    protected Usuario() {
        // exigido pelo JPA
    }

    public Usuario(String nome, String email, String senhaHash) {
        this.nome = nome;
        this.email = email;
        this.senhaHash = senhaHash;
    }

    /** Conta criada pelo formulário de cadastro: só entra depois de confirmar o e-mail. */
    public void aguardarConfirmacaoDeEmail() {
        this.emailConfirmado = false;
    }

    public void confirmarEmail() {
        this.emailConfirmado = true;
    }

    public boolean isEmailConfirmado() { return emailConfirmado; }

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
    public void definirPerfil(String miniCurriculo, String linkPortfolio) {
        this.miniCurriculo = miniCurriculo;
        this.linkPortfolio = linkPortfolio;
    }

    public String getMiniCurriculo() { return miniCurriculo; }
    public String getLinkPortfolio() { return linkPortfolio; }
    public String getFoto() { return foto; }

    public void definirFoto(String foto) {
        this.foto = foto;
    }

    /** Endereço da foto (com a versão no fim, para o navegador buscar a nova depois de trocar), ou nulo. */
    public String getFotoUrl() {
        return foto == null ? null : "/usuarios/" + id + "/foto?v=" + foto.substring(0, 8);
    }
}
