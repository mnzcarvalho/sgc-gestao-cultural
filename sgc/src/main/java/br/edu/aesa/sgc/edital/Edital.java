package br.edu.aesa.sgc.edital;

import br.edu.aesa.sgc.projeto.Projeto;
import jakarta.persistence.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Edital cadastrado manualmente num projeto, com a lista de documentos que ele exige. */
@Entity
@Table(name = "editais")
public class Edital {

    /** Marcos comuns de um edital, na ordem em que costumam acontecer. Fora desta lista, a pessoa escolhe "Outra" e escreve. */
    public static final List<String> MARCOS = List.of(
            "Resultado da habilitação", "Resultado preliminar", "Prazo de recurso", "Resultado final",
            "Envio dos documentos de habilitação", "Assinatura do termo", "Recebimento do recurso",
            "Início da execução", "Relatório de execução", "Prestação de contas");

    /** Valor do item "Outra" na lista de marcos. */
    public static final String OUTRO_MARCO = "OUTRA";

    /** Junta a escolha da lista com o texto livre de "Outra". */
    public static String marcoEscolhido(String opcao, String outra) {
        if (!OUTRO_MARCO.equals(opcao)) {
            return opcao;
        }
        if (outra == null || outra.isBlank()) {
            throw new br.edu.aesa.sgc.projeto.RegraDeNegocioException("Escreva qual é o próximo marco.");
        }
        return outra;
    }

    /** O marco atual não está na lista (foi escrito em "Outra"). */
    public boolean isMarcoPersonalizado() {
        return proximaEtapa != null && !MARCOS.contains(proximaEtapa);
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "projeto_id")
    private Projeto projeto;

    @Column(nullable = false, length = 160)
    private String nome;

    @Column(length = 160)
    private String orgao;

    @Column(nullable = false)
    private LocalDate prazoInscricao;

    @Column(length = 500)
    private String link;

    /** Em que pé está a participação. Nulo em editais antigos = interesse. */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private StatusInscricao status = StatusInscricao.INTERESSE;

    /** Próximo marco depois da inscrição (ex.: "Resultado preliminar") e a data dele. Gera alerta perto. */
    @Column(length = 120)
    private String proximaEtapa;

    private LocalDate proximaData;

    @ElementCollection
    @CollectionTable(name = "edital_documentos_exigidos", joinColumns = @JoinColumn(name = "edital_id"))
    @OrderColumn(name = "posicao")
    @Column(name = "documento", nullable = false, length = 160)
    private List<String> documentosExigidos = new ArrayList<>();

    protected Edital() {
        // exigido pelo JPA
    }

    public Edital(Projeto projeto, String nome, String orgao, LocalDate prazoInscricao, String link,
                  List<String> documentosExigidos) {
        this.projeto = projeto;
        alterar(nome, orgao, prazoInscricao, link, documentosExigidos);
    }

    public void alterar(String nome, String orgao, LocalDate prazoInscricao, String link, List<String> documentosExigidos) {
        this.nome = nome;
        this.orgao = orgao;
        this.prazoInscricao = prazoInscricao;
        this.link = link;
        this.documentosExigidos.clear();
        this.documentosExigidos.addAll(documentosExigidos);
    }

    public void acompanhar(StatusInscricao novo, String etapa, LocalDate data) {
        this.status = novo;
        this.proximaEtapa = etapa;
        this.proximaData = data;
    }

    public StatusInscricao getStatus() { return status == null ? StatusInscricao.INTERESSE : status; }
    public String getProximaEtapa() { return proximaEtapa; }
    public LocalDate getProximaData() { return proximaData; }

    public Long getId() { return id; }
    /** Endereço do edital: sempre dentro do projeto dele. */
    public String getEndereco() { return "/projetos/" + projeto.getId() + "/editais/" + id; }

    public Projeto getProjeto() { return projeto; }
    public String getNome() { return nome; }
    public String getOrgao() { return orgao; }
    public LocalDate getPrazoInscricao() { return prazoInscricao; }
    public String getLink() { return link; }
    public List<String> getDocumentosExigidos() { return documentosExigidos; }
}
