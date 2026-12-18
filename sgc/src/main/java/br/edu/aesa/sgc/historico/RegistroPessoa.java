package br.edu.aesa.sgc.historico;

import br.edu.aesa.sgc.usuario.Usuario;
import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Um fato do histórico de Pessoas (ex.: "Você excluiu o documento RG de Zé").
 * Perfis são de quem os cadastrou, então só o dono vê. Guarda o id e o nome da pessoa
 * sem chave estrangeira, para o registro continuar depois que o perfil for apagado.
 */
@Entity
@Table(name = "historico_pessoas", indexes = @Index(name = "idx_historico_pessoas_dono", columnList = "dono_id, quando"))
public class RegistroPessoa {

    /** O que aconteceu, para o selo e o filtro. */
    public enum Tipo {
        ENVIO("Enviado"), EDICAO("Alterado"), LIXEIRA("Para a lixeira"), RESTAURACAO("Restaurado"),
        APAGADO("Apagado de vez"), PROJETO("Projeto"), PERFIL("Perfil");

        private final String rotulo;

        Tipo(String rotulo) { this.rotulo = rotulo; }

        public String getRotulo() { return rotulo; }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "dono_id")
    private Usuario dono;

    /** Id do perfil (contato); fica mesmo depois de o perfil ser apagado. */
    @Column(nullable = false)
    private Long contatoId;

    @Column(nullable = false, length = 120)
    private String contatoNome;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Tipo tipo;

    /** O texto, sem o sujeito (ex.: "excluiu o documento RG"). */
    @Column(nullable = false, length = Evento.TAMANHO_DESCRICAO)
    private String descricao;

    /** Feito pelo sistema (ex.: lixeira apagando depois de 10 dias), não pela pessoa. */
    @Column(nullable = false)
    private boolean automatico;

    @Column(nullable = false)
    private LocalDateTime quando;

    protected RegistroPessoa() {
        // exigido pelo JPA
    }

    public RegistroPessoa(Usuario dono, Long contatoId, String contatoNome, Tipo tipo, String descricao,
                          boolean automatico, LocalDateTime quando) {
        this.dono = dono;
        this.contatoId = contatoId;
        this.contatoNome = contatoNome.length() > 120 ? contatoNome.substring(0, 120) : contatoNome;
        this.tipo = tipo;
        this.descricao = descricao.length() > Evento.TAMANHO_DESCRICAO
                ? descricao.substring(0, Evento.TAMANHO_DESCRICAO) : descricao;
        this.automatico = automatico;
        this.quando = quando;
    }

    public Long getId() { return id; }
    public Long getContatoId() { return contatoId; }
    public String getContatoNome() { return contatoNome; }
    public Tipo getTipo() { return tipo; }
    public String getDescricao() { return descricao; }
    public boolean isAutomatico() { return automatico; }
    public LocalDateTime getQuando() { return quando; }
}
