package br.edu.aesa.sgc.chat;

import jakarta.persistence.*;

/**
 * Até que mensagem uma pessoa já leu numa conversa. Serve para contar as não lidas.
 * A conversa é um projeto (projetoId) ou outra pessoa (parceiroId).
 */
@Entity
@Table(name = "leituras_chat",
        uniqueConstraints = @UniqueConstraint(columnNames = {"usuario_id", "projeto_id", "parceiro_id"}))
public class LeituraChat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(name = "projeto_id")
    private Long projetoId;

    @Column(name = "parceiro_id")
    private Long parceiroId;

    @Column(nullable = false)
    private Long ultimaLida;

    protected LeituraChat() {
        // exigido pelo JPA
    }

    LeituraChat(Long usuarioId, Long projetoId, Long parceiroId) {
        this.usuarioId = usuarioId;
        this.projetoId = projetoId;
        this.parceiroId = parceiroId;
        this.ultimaLida = 0L;
    }

    /** Só avança: abrir uma página antiga não "desmarca" o que já foi lido. */
    void leuAte(Long mensagemId) {
        if (mensagemId != null && mensagemId > ultimaLida) {
            ultimaLida = mensagemId;
        }
    }

    public Long getUltimaLida() { return ultimaLida; }
}
