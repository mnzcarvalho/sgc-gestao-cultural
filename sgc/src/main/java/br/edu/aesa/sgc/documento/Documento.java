package br.edu.aesa.sgc.documento;

import br.edu.aesa.sgc.catalogo.Opcao;
import br.edu.aesa.sgc.projeto.Integrante;
import br.edu.aesa.sgc.projeto.Projeto;
import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Documento de uma pessoa da equipe dentro de um projeto (ex.: RG, currículo, certidão).
 * O arquivo fica numa pasta do servidor. A categoria vem do catálogo (padrão ou criada pela pessoa).
 */
@Entity
@Table(name = "documentos")
public class Documento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "projeto_id")
    private Projeto projeto;

    /** A pessoa da equipe a quem o documento pertence (com ou sem login). */
    @ManyToOne(optional = false)
    @JoinColumn(name = "dono_id")
    private Integrante dono;

    @ManyToOne(optional = false)
    @JoinColumn(name = "categoria_id")
    private Opcao categoria;

    @Column(nullable = false)
    private String nomeOriginal;

    /** Nome do arquivo na pasta do servidor (aleatório, nunca vem do usuário). */
    @Column(nullable = false, unique = true)
    private String nomeArmazenado;

    @Column(length = 100)
    private String contentType;

    private long tamanho;

    private LocalDate validade;

    @Column(nullable = false)
    private LocalDateTime enviadoEm;

    /**
     * Documento geral do perfil de onde este veio (marcado para entrar no projeto). Nulo quando foi enviado
     * direto no projeto. Mudanças de categoria e validade no geral valem também aqui.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "origem_id")
    private DocumentoPessoal origem;

    protected Documento() {
        // exigido pelo JPA
    }

    public Documento(Projeto projeto, Integrante dono, Opcao categoria, String nomeOriginal, String nomeArmazenado,
                     String contentType, long tamanho, LocalDate validade, LocalDateTime enviadoEm) {
        this.projeto = projeto;
        this.dono = dono;
        this.categoria = categoria;
        this.nomeOriginal = nomeOriginal;
        this.nomeArmazenado = nomeArmazenado;
        this.contentType = contentType;
        this.tamanho = tamanho;
        this.validade = validade;
        this.enviadoEm = enviadoEm;
    }

    public void vincularOrigem(DocumentoPessoal origem) {
        this.origem = origem;
    }

    public DocumentoPessoal getOrigem() { return origem; }

    public void alterar(Opcao categoria, LocalDate validade) {
        this.categoria = categoria;
        this.validade = validade;
    }

    /**
     * Quem pode ver este documento:
     * - de pessoa da agenda particular: só quem a cadastrou;
     * - de pessoa com login: gestores (criador e gerente) e a própria pessoa.
     */
    public boolean visivelPara(Long usuarioId, boolean gestor) {
        if (dono.getContato() != null) {
            return dono.ehContatoDe(usuarioId);
        }
        return gestor || dono.ehUsuario(usuarioId);
    }

    public Long getId() { return id; }
    public Projeto getProjeto() { return projeto; }
    public Integrante getDono() { return dono; }
    public Opcao getCategoria() { return categoria; }
    /** O nome da categoria (é o que a conferência de editais compara). */
    public String getTipo() { return categoria.getNome(); }
    public String getNomeOriginal() { return nomeOriginal; }
    public String getNomeArmazenado() { return nomeArmazenado; }
    public String getContentType() { return contentType; }
    public long getTamanho() { return tamanho; }
    public LocalDate getValidade() { return validade; }
    public LocalDateTime getEnviadoEm() { return enviadoEm; }

    /** Extensão do arquivo em maiúsculas (PDF, JPG...), para o ícone da lista. */
    public String getExtensao() {
        int ponto = nomeArmazenado.lastIndexOf('.');
        return ponto < 0 ? "ARQ" : nomeArmazenado.substring(ponto + 1).toUpperCase(java.util.Locale.ROOT);
    }
}
