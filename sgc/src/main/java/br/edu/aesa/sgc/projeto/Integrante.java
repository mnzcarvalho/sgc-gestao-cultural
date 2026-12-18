package br.edu.aesa.sgc.projeto;

import br.edu.aesa.sgc.catalogo.Opcao;
import br.edu.aesa.sgc.contato.Contato;
import br.edu.aesa.sgc.usuario.Usuario;
import jakarta.persistence.*;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Uma pessoa na equipe de um projeto. Há dois tipos:
 * - com login: ligada a um Usuario, que também tem uma Participacao (as permissões);
 * - sem login: ligada a um Contato da agenda particular de quem a adicionou. Ela NÃO acessa o sistema,
 *   e só o dono da agenda a vê.
 * Os documentos pertencem ao Integrante, e as funções (Cinegrafista, Músico...) valem para este projeto.
 */
@Entity
@Table(name = "integrantes")
public class Integrante {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "projeto_id")
    private Projeto projeto;

    /** Preenchido só quando a pessoa tem login. */
    @ManyToOne
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    /** Preenchido só quando a pessoa vem da agenda particular de alguém. */
    @ManyToOne
    @JoinColumn(name = "contato_id")
    private Contato contato;

    @ManyToMany
    @JoinTable(name = "integrante_funcoes",
            joinColumns = @JoinColumn(name = "integrante_id"),
            inverseJoinColumns = @JoinColumn(name = "opcao_id"))
    private Set<Opcao> funcoes = new LinkedHashSet<>();

    /** Ordem na tabela da equipe (escolhida arrastando). Nulo = vai para o fim, por ordem de entrada. */
    private Integer posicao;

    /** Ficha técnica só deste projeto (escrita pelo criador ou por um gerente). Nulo = vale o texto da própria pessoa. */
    @Column(name = "mini_curriculo_no_projeto", length = 1000)
    private String miniCurriculoNoProjeto;

    @Column(name = "link_portfolio_no_projeto", length = 300)
    private String linkPortfolioNoProjeto;

    protected Integrante() {
        // exigido pelo JPA
    }

    Integrante(Projeto projeto, Usuario usuario) {
        this.projeto = projeto;
        this.usuario = usuario;
    }

    Integrante(Projeto projeto, Contato contato) {
        this.projeto = projeto;
        this.contato = contato;
    }

    public void definirFuncoes(Collection<Opcao> novas) {
        funcoes.clear();
        funcoes.addAll(novas);
    }

    public boolean temFuncao(Long opcaoId) {
        return funcoes.stream().anyMatch(f -> f.getId() != null && f.getId().equals(opcaoId));
    }

    public boolean temLogin() {
        return usuario != null;
    }

    public boolean ehUsuario(Long usuarioId) {
        return usuario != null && usuario.getId() != null && usuario.getId().equals(usuarioId);
    }

    /** Verdadeiro se esta pessoa é um contato da agenda particular deste usuário. */
    public boolean ehContatoDe(Long usuarioId) {
        return contato != null && contato.ehDe(usuarioId);
    }

    public Long getId() { return id; }
    public Projeto getProjeto() { return projeto; }
    public Usuario getUsuario() { return usuario; }
    public Contato getContato() { return contato; }
    public String getNome() { return usuario != null ? usuario.getNome() : contato.getNome(); }
    public String getEmail() { return usuario != null ? usuario.getEmail() : contato.getEmail(); }
    public String getTelefone() { return contato != null ? contato.getTelefone() : null; }
    public String getObservacao() { return contato != null ? contato.getObservacao() : null; }
    /** O que vai na ficha deste projeto: o texto escrito para ele, ou o da própria pessoa. */
    public String getMiniCurriculo() { return miniCurriculoNoProjeto != null ? miniCurriculoNoProjeto : getMiniCurriculoDaPessoa(); }
    public String getLinkPortfolio() { return linkPortfolioNoProjeto != null ? linkPortfolioNoProjeto : getLinkPortfolioDaPessoa(); }
    public String getMiniCurriculoDaPessoa() { return usuario != null ? usuario.getMiniCurriculo() : contato.getMiniCurriculo(); }
    public String getLinkPortfolioDaPessoa() { return usuario != null ? usuario.getLinkPortfolio() : contato.getLinkPortfolio(); }
    /** Verdadeiro se a ficha desta pessoa foi ajustada só para este projeto. */
    public boolean isFichaDoProjeto() { return miniCurriculoNoProjeto != null || linkPortfolioNoProjeto != null; }

    /** Guarda a ficha só neste projeto; o que for igual ao texto da pessoa não é guardado (continua acompanhando o dela). */
    void definirFicha(String mini, String link) {
        this.miniCurriculoNoProjeto = java.util.Objects.equals(mini, getMiniCurriculoDaPessoa()) ? null : mini;
        this.linkPortfolioNoProjeto = java.util.Objects.equals(link, getLinkPortfolioDaPessoa()) ? null : link;
    }

    void voltarFichaDaPessoa() {
        this.miniCurriculoNoProjeto = null;
        this.linkPortfolioNoProjeto = null;
    }
    public Set<Opcao> getFuncoes() { return funcoes; }
    public Integer getPosicao() { return posicao; }

    void posicionar(int novaPosicao) {
        this.posicao = novaPosicao;
    }
}
