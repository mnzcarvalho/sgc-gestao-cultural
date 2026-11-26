package br.edu.aesa.sgc.orcamento;

import br.edu.aesa.sgc.projeto.Projeto;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Uma linha da planilha orçamentária: o que é, quanto, a que preço e por quê. */
@Entity
@Table(name = "itens_orcamento", indexes = @Index(name = "idx_orcamento_projeto", columnList = "projeto_id, etapa, posicao"))
public class ItemOrcamento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "projeto_id")
    private Projeto projeto;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EtapaOrcamento etapa;

    @Column(nullable = false, length = 160)
    private String descricao;

    @Column(length = 500)
    private String justificativa;

    @Column(nullable = false, length = 30)
    private String unidade;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal quantidade;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal valorUnitario;

    /** De onde veio o preço (orçamento de fornecedor, SALIC, tabela...). Os editais pedem. */
    @Column(length = 160)
    private String referenciaPreco;

    @Column(nullable = false)
    private int posicao;

    protected ItemOrcamento() {
        // exigido pelo JPA
    }

    public ItemOrcamento(Projeto projeto, EtapaOrcamento etapa, String descricao, String justificativa, String unidade,
                         BigDecimal quantidade, BigDecimal valorUnitario, String referenciaPreco, int posicao) {
        this.projeto = projeto;
        this.posicao = posicao;
        alterar(etapa, descricao, justificativa, unidade, quantidade, valorUnitario, referenciaPreco);
    }

    void alterar(EtapaOrcamento etapa, String descricao, String justificativa, String unidade,
                 BigDecimal quantidade, BigDecimal valorUnitario, String referenciaPreco) {
        this.etapa = etapa;
        this.descricao = descricao;
        this.justificativa = justificativa;
        this.unidade = unidade;
        this.quantidade = quantidade;
        this.valorUnitario = valorUnitario;
        this.referenciaPreco = referenciaPreco;
    }

    void posicionar(int posicao) {
        this.posicao = posicao;
    }

    /** Quantidade x valor unitário, arredondado em centavos. */
    public BigDecimal getTotal() {
        return quantidade.multiply(valorUnitario).setScale(2, RoundingMode.HALF_UP);
    }

    public Long getId() { return id; }
    public Projeto getProjeto() { return projeto; }
    public EtapaOrcamento getEtapa() { return etapa; }
    public String getDescricao() { return descricao; }
    public String getJustificativa() { return justificativa; }
    public String getUnidade() { return unidade; }
    public BigDecimal getQuantidade() { return quantidade; }
    public BigDecimal getValorUnitario() { return valorUnitario; }
    public String getReferenciaPreco() { return referenciaPreco; }
    public int getPosicao() { return posicao; }
}
