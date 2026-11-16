package br.edu.aesa.sgc.documento;

import br.edu.aesa.sgc.projeto.Projeto;
import br.edu.aesa.sgc.usuario.Usuario;
import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Documento de uma pessoa dentro de um projeto (ex.: RG, currículo, certidão). O arquivo fica numa pasta do servidor. */
@Entity
@Table(name = "documentos")
public class Documento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "projeto_id")
    private Projeto projeto;

    /** A pessoa a quem o documento pertence. */
    @ManyToOne(optional = false)
    @JoinColumn(name = "dono_id")
    private Usuario dono;

    @Column(nullable = false, length = 80)
    private String tipo;

    @Column(nullable = false)
    private String nomeOriginal;

    /** Nome do arquivo na pasta do servidor (aleatório, nunca vem do usuário). */
    @Column(nullable = false, unique = true)
    private String nomeArmazenado;

    private String contentType;

    private long tamanho;

    private LocalDate validade;

    @Column(nullable = false)
    private LocalDateTime enviadoEm;

    protected Documento() {
        // exigido pelo JPA
    }

    public Documento(Projeto projeto, Usuario dono, String tipo, String nomeOriginal, String nomeArmazenado,
                     String contentType, long tamanho, LocalDate validade, LocalDateTime enviadoEm) {
        this.projeto = projeto;
        this.dono = dono;
        this.tipo = tipo;
        this.nomeOriginal = nomeOriginal;
        this.nomeArmazenado = nomeArmazenado;
        this.contentType = contentType;
        this.tamanho = tamanho;
        this.validade = validade;
        this.enviadoEm = enviadoEm;
    }

    public void alterar(String tipo, LocalDate validade) {
        this.tipo = tipo;
        this.validade = validade;
    }

    public Long getId() { return id; }
    public Projeto getProjeto() { return projeto; }
    public Usuario getDono() { return dono; }
    public String getTipo() { return tipo; }
    public String getNomeOriginal() { return nomeOriginal; }
    public String getNomeArmazenado() { return nomeArmazenado; }
    public String getContentType() { return contentType; }
    public long getTamanho() { return tamanho; }
    public LocalDate getValidade() { return validade; }
    public LocalDateTime getEnviadoEm() { return enviadoEm; }
}
