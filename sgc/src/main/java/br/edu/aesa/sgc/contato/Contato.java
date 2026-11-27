package br.edu.aesa.sgc.contato;

import br.edu.aesa.sgc.usuario.Usuario;
import jakarta.persistence.*;

/**
 * Pessoa da agenda particular de um produtor. Não tem login nem acesso ao sistema: só o dono da agenda
 * vê o contato (e os documentos dele). Serve para montar a equipe de um projeto sozinho,
 * recebendo os documentos por e-mail ou WhatsApp e enviando em nome da pessoa.
 */
@Entity
@Table(name = "contatos")
public class Contato {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "dono_id")
    private Usuario dono;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(length = 160)
    private String email;

    @Column(length = 40)
    private String telefone;

    @Column(length = 400)
    private String observacao;

    /** Mini currículo para a ficha técnica dos editais (até 1.000 caracteres). */
    @Column(length = 1000)
    private String miniCurriculo;

    /** Portfólio on-line (site, Instagram, YouTube...). */
    @Column(length = 300)
    private String linkPortfolio;

    protected Contato() {
        // exigido pelo JPA
    }

    public Contato(Usuario dono, String nome, String email, String telefone, String observacao) {
        this.dono = dono;
        atualizar(nome, email, telefone, observacao);
    }

    public void atualizar(String nome, String email, String telefone, String observacao) {
        this.nome = nome;
        this.email = email;
        this.telefone = br.edu.aesa.sgc.comum.Telefone.formatar(telefone);
        this.observacao = observacao;
    }

    public boolean ehDe(Long usuarioId) {
        return dono != null && dono.getId() != null && dono.getId().equals(usuarioId);
    }

    public Long getId() { return id; }
    public Usuario getDono() { return dono; }
    public String getNome() { return nome; }
    public String getEmail() { return email; }
    /** Sempre formatado, inclusive o que foi gravado antes da máscara existir. */
    public String getTelefone() { return br.edu.aesa.sgc.comum.Telefone.formatar(telefone); }
    public String getObservacao() { return observacao; }
    public void definirPerfil(String miniCurriculo, String linkPortfolio) {
        this.miniCurriculo = miniCurriculo;
        this.linkPortfolio = linkPortfolio;
    }

    public String getMiniCurriculo() { return miniCurriculo; }
    public String getLinkPortfolio() { return linkPortfolio; }
}
