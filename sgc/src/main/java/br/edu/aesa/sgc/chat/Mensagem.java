package br.edu.aesa.sgc.chat;

import br.edu.aesa.sgc.projeto.Projeto;
import br.edu.aesa.sgc.usuario.Usuario;
import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Uma mensagem do chat. Ou é do chat de um projeto (projeto preenchido, toda a equipe com acesso lê),
 * ou é pessoal entre duas pessoas (destinatário preenchido, só as duas leem).
 */
@Entity
@Table(name = "mensagens", indexes = {
        @Index(name = "ix_mensagens_projeto", columnList = "projeto_id, id"),
        @Index(name = "ix_mensagens_pessoal", columnList = "remetente_id, destinatario_id, id")
})
public class Mensagem {

    public static final int TAMANHO_MAXIMO = 2000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "projeto_id")
    private Projeto projeto;

    @ManyToOne(optional = false)
    @JoinColumn(name = "remetente_id")
    private Usuario remetente;

    @ManyToOne
    @JoinColumn(name = "destinatario_id")
    private Usuario destinatario;

    @Column(nullable = false, length = TAMANHO_MAXIMO)
    private String texto;

    @Column(nullable = false)
    private LocalDateTime quando;

    protected Mensagem() {
        // exigido pelo JPA
    }

    private Mensagem(Projeto projeto, Usuario remetente, Usuario destinatario, String texto, LocalDateTime quando) {
        this.projeto = projeto;
        this.remetente = remetente;
        this.destinatario = destinatario;
        this.texto = texto;
        this.quando = quando;
    }

    static Mensagem noProjeto(Projeto projeto, Usuario remetente, String texto, LocalDateTime quando) {
        return new Mensagem(projeto, remetente, null, texto, quando);
    }

    static Mensagem pessoal(Usuario remetente, Usuario destinatario, String texto, LocalDateTime quando) {
        return new Mensagem(null, remetente, destinatario, texto, quando);
    }

    public Long getId() { return id; }
    public Projeto getProjeto() { return projeto; }
    public Usuario getRemetente() { return remetente; }
    public Usuario getDestinatario() { return destinatario; }
    public String getTexto() { return texto; }
    public LocalDateTime getQuando() { return quando; }

    public boolean enviadaPor(Long usuarioId) {
        return remetente.getId().equals(usuarioId);
    }
}
