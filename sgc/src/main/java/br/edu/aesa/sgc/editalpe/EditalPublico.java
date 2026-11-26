package br.edu.aesa.sgc.editalpe;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/**
 * Edital público de Pernambuco trazido automaticamente de uma fonte aberta (Mapa Cultural de PE e
 * mapas municipais). Não pertence a nenhum projeto: é o catálogo que todos consultam.
 * A chave natural é (fonte, idExterno); cada sincronização atualiza o registro em vez de duplicar.
 */
@Entity
@Table(name = "editais_publicos",
        uniqueConstraints = @UniqueConstraint(columnNames = {"fonte", "id_externo"}),
        indexes = @Index(name = "idx_editais_publicos_ate", columnList = "inscricoes_ate"))
public class EditalPublico {

    static final String SEPARADOR = "|";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 40)
    private String fonte;

    @Column(name = "id_externo", nullable = false, length = 40)
    private String idExterno;

    @Column(nullable = false, length = 400)
    private String titulo;

    @Column(length = 255)
    private String orgao;

    @Column(length = 10000)
    private String descricao;

    /** Áreas culturais separadas por "|" (ex.: Música|Teatro). */
    @Column(length = 1000)
    private String areas;

    @Column(length = 60)
    private String tipo;

    /** Quem pode se inscrever, separado por "|" (Pessoa Física, MEI, Coletivo, Pessoa Jurídica). */
    @Column(length = 255)
    private String proponentes;

    @Column(name = "inscricoes_desde")
    private LocalDateTime inscricoesDesde;

    /** Nulo quando é fluxo contínuo (inscrições sem data para acabar). */
    @Column(name = "inscricoes_ate")
    private LocalDateTime inscricoesAte;

    private boolean fluxoContinuo;

    @Column(precision = 14, scale = 2)
    private BigDecimal valor;

    private Integer vagas;

    @Column(length = 500)
    private String link;

    @Column(length = 20)
    private String mecanismo;

    @Column(length = 20)
    private String abrangencia;

    @Column(length = 120)
    private String municipio;

    /** Primeira vez que o sistema viu este edital (para "novos"). */
    @Column(nullable = false)
    private LocalDateTime descobertoEm;

    /** Última sincronização em que a fonte ainda listava o edital. */
    @Column(nullable = false)
    private LocalDateTime vistoEm;

    /** Falso quando a fonte deixou de publicar o edital (cancelado ou despublicado). */
    private boolean ativo = true;

    protected EditalPublico() {
        // exigido pelo JPA
    }

    EditalPublico(String fonte, String idExterno, LocalDateTime agora) {
        this.fonte = fonte;
        this.idExterno = idExterno;
        this.descobertoEm = agora;
        this.vistoEm = agora;
    }

    /** Copia os dados vindos da fonte. Textos longos são cortados no limite das colunas. */
    void atualizar(EditalImportado e, LocalDateTime agora) {
        this.titulo = cortar(e.titulo(), 400);
        this.orgao = cortar(e.orgao(), 255);
        this.descricao = cortar(e.descricao(), 10000);
        this.areas = cortar(String.join(SEPARADOR, e.areas()), 1000);
        this.tipo = cortar(e.tipo(), 60);
        this.proponentes = cortar(String.join(SEPARADOR, e.proponentes()), 255);
        this.inscricoesDesde = e.inscricoesDesde();
        this.inscricoesAte = e.inscricoesAte();
        this.fluxoContinuo = e.fluxoContinuo();
        this.valor = e.valor();
        this.vagas = e.vagas();
        this.link = cortar(e.link(), 500);
        Classificacao c = Classificacao.de(e);
        this.mecanismo = c.mecanismo();
        this.abrangencia = c.abrangencia();
        this.municipio = cortar(c.municipio(), 120);
        this.vistoEm = agora;
        this.ativo = true;
    }

    void desativar() {
        this.ativo = false;
    }

    public SituacaoEdital situacao(LocalDateTime agora) {
        if (inscricoesDesde != null && inscricoesDesde.isAfter(agora)) {
            return SituacaoEdital.FUTURA;
        }
        if (fluxoContinuo) {
            return SituacaoEdital.CONTINUO;
        }
        if (inscricoesAte != null && inscricoesAte.isBefore(agora)) {
            return SituacaoEdital.ENCERRADA;
        }
        if (inscricoesAte != null && !inscricoesAte.isAfter(agora.plusDays(SituacaoEdital.DIAS_ENCERRANDO))) {
            return SituacaoEdital.ENCERRANDO;
        }
        return SituacaoEdital.ABERTA;
    }

    public List<String> getListaAreas() {
        return dividir(areas);
    }

    public List<String> getListaProponentes() {
        return dividir(proponentes);
    }

    private static List<String> dividir(String texto) {
        return texto == null || texto.isBlank() ? List.of()
                : Arrays.stream(texto.split("\\" + SEPARADOR)).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    static String cortar(String texto, int max) {
        if (texto == null) {
            return null;
        }
        String t = texto.strip();
        if (t.isEmpty()) {
            return null;
        }
        return t.length() <= max ? t : t.substring(0, max - 1).strip() + "…";
    }

    public Long getId() { return id; }
    public String getFonte() { return fonte; }
    public String getIdExterno() { return idExterno; }
    public String getTitulo() { return titulo; }
    /** Título para mostrar (sem gritar em maiúsculas). */
    public String getTituloExibicao() { return TextoExibicao.suavizar(titulo); }
    public String getOrgaoExibicao() { return TextoExibicao.suavizar(orgao); }
    public String getOrgao() { return orgao; }
    public String getDescricao() { return descricao; }
    public String getTipo() { return tipo; }
    public LocalDateTime getInscricoesDesde() { return inscricoesDesde; }
    public LocalDateTime getInscricoesAte() { return inscricoesAte; }
    public boolean isFluxoContinuo() { return fluxoContinuo; }
    public BigDecimal getValor() { return valor; }
    public Integer getVagas() { return vagas; }
    public String getLink() { return link; }
    public String getMecanismo() { return mecanismo; }
    public String getAbrangencia() { return abrangencia; }
    public String getMunicipio() { return municipio; }
    public LocalDateTime getDescobertoEm() { return descobertoEm; }
    public LocalDateTime getVistoEm() { return vistoEm; }
    public boolean isAtivo() { return ativo; }
}
