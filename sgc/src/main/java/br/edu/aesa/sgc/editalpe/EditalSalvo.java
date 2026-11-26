package br.edu.aesa.sgc.editalpe;

import br.edu.aesa.sgc.usuario.Usuario;
import jakarta.persistence.*;

import java.time.LocalDateTime;

/** Um edital público que a pessoa marcou para acompanhar. Aparece em "Salvos" e gera alerta perto do fim. */
@Entity
@Table(name = "editais_salvos", uniqueConstraints = @UniqueConstraint(columnNames = {"usuario_id", "edital_id"}))
public class EditalSalvo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @ManyToOne(optional = false)
    @JoinColumn(name = "edital_id")
    private EditalPublico edital;

    @Column(nullable = false)
    private LocalDateTime salvoEm;

    protected EditalSalvo() {
        // exigido pelo JPA
    }

    EditalSalvo(Usuario usuario, EditalPublico edital, LocalDateTime salvoEm) {
        this.usuario = usuario;
        this.edital = edital;
        this.salvoEm = salvoEm;
    }

    public Long getId() { return id; }
    public Usuario getUsuario() { return usuario; }
    public EditalPublico getEdital() { return edital; }
    public LocalDateTime getSalvoEm() { return salvoEm; }
}
