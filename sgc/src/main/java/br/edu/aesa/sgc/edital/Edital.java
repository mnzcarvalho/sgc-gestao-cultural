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

    public Long getId() { return id; }
    public Projeto getProjeto() { return projeto; }
    public String getNome() { return nome; }
    public String getOrgao() { return orgao; }
    public LocalDate getPrazoInscricao() { return prazoInscricao; }
    public String getLink() { return link; }
    public List<String> getDocumentosExigidos() { return documentosExigidos; }
}
