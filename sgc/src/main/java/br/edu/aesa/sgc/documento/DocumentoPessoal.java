package br.edu.aesa.sgc.documento;

import br.edu.aesa.sgc.catalogo.Opcao;
import br.edu.aesa.sgc.contato.Contato;
import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Documento geral de um perfil (RG, currículo, comprovante...), enviado uma vez só.
 * Para valer num projeto, é marcado na página do perfil: aí o sistema cria o documento do projeto a partir dele.
 */
@Entity
@Table(name = "documentos_pessoais")
public class DocumentoPessoal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "contato_id")
    private Contato contato;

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

    /** Quando foi para a lixeira (nulo = documento ativo). Depois de {@link #DIAS_NA_LIXEIRA} dias é apagado de vez. */
    private LocalDateTime excluidoEm;

    /** Projetos em que ele estava incluído quando foi para a lixeira (ids separados por vírgula), para restaurar. */
    @Column(length = 1000)
    private String projetosAoExcluir;

    public static final int DIAS_NA_LIXEIRA = 10;

    protected DocumentoPessoal() {
        // exigido pelo JPA
    }

    public DocumentoPessoal(Contato contato, Opcao categoria, String nomeOriginal, String nomeArmazenado,
                            String contentType, long tamanho, LocalDate validade, LocalDateTime enviadoEm) {
        this.contato = contato;
        this.categoria = categoria;
        this.nomeOriginal = nomeOriginal;
        this.nomeArmazenado = nomeArmazenado;
        this.contentType = contentType;
        this.tamanho = tamanho;
        this.validade = validade;
        this.enviadoEm = enviadoEm;
    }

    public void alterar(Opcao categoria, LocalDate validade) {
        this.categoria = categoria;
        this.validade = validade;
    }

    /** Manda para a lixeira guardando em quais projetos estava incluído. */
    public void mandarParaLixeira(LocalDateTime quando, java.util.Collection<Long> projetoIds) {
        this.excluidoEm = quando;
        this.projetosAoExcluir = projetoIds.isEmpty() ? null
                : projetoIds.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(","));
    }

    /** Tira da lixeira. Devolve os projetos em que ele estava incluído. */
    public java.util.List<Long> restaurar() {
        java.util.List<Long> ids = projetosAoExcluir == null ? java.util.List.of()
                : java.util.Arrays.stream(projetosAoExcluir.split(",")).map(Long::valueOf).toList();
        this.excluidoEm = null;
        this.projetosAoExcluir = null;
        return ids;
    }

    public boolean isNaLixeira() { return excluidoEm != null; }
    public LocalDateTime getExcluidoEm() { return excluidoEm; }
    /** Quando sai da lixeira e é apagado de vez. */
    public LocalDateTime getApagaEm() { return excluidoEm == null ? null : excluidoEm.plusDays(DIAS_NA_LIXEIRA); }
    /** Quantos dias (arredondando para cima) faltam para ser apagado de vez; 0 se não está na lixeira. */
    public long getDiasParaApagar() {
        if (excluidoEm == null) return 0;
        long horas = java.time.Duration.between(LocalDateTime.now(), getApagaEm()).toHours();
        return Math.max(1, (horas + 23) / 24);
    }

    public Long getId() { return id; }
    public Contato getContato() { return contato; }
    public Opcao getCategoria() { return categoria; }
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
