package br.edu.aesa.sgc.projeto;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "projetos")
public class Projeto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(length = 120)
    private String nome;

    @Column(length = 2000)
    private String descricao;

    private LocalDate prazoFinal;

    /** Teto da planilha orçamentária (normalmente o valor máximo do edital). Opcional. */
    @Column(precision = 14, scale = 2)
    private java.math.BigDecimal limiteOrcamento;

    @OneToMany(mappedBy = "projeto", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Participacao> participacoes = new ArrayList<>();

    @OneToMany(mappedBy = "projeto", cascade = CascadeType.ALL, orphanRemoval = true)
    private java.util.Set<Integrante> integrantes = new java.util.LinkedHashSet<>();

    protected Projeto() {
        // exigido pelo JPA
    }

    public Projeto(String nome, String descricao, LocalDate prazoFinal) {
        this.nome = nome;
        this.descricao = descricao;
        this.prazoFinal = prazoFinal;
    }

    public Long getId() { return id; }
    public String getNome() { return nome; }
    public String getDescricao() { return descricao; }
    public LocalDate getPrazoFinal() { return prazoFinal; }
    public java.math.BigDecimal getLimiteOrcamento() { return limiteOrcamento; }

    public void definirLimiteOrcamento(java.math.BigDecimal limite) {
        this.limiteOrcamento = limite;
    }
    public List<Participacao> getParticipacoes() { return participacoes; }
    public java.util.Set<Integrante> getIntegrantes() { return integrantes; }

    /** O integrante ligado a este usuário, criado se ainda não existir (toda pessoa com login tem um). */
    public Integrante garantirIntegrante(br.edu.aesa.sgc.usuario.Usuario usuario) {
        return integrantes.stream()
                .filter(i -> i.getUsuario() != null && mesmaPessoa(i.getUsuario(), usuario))
                .findFirst()
                .orElseGet(() -> {
                    Integrante novo = new Integrante(this, usuario);
                    integrantes.add(novo);
                    return novo;
                });
    }

    public java.util.Optional<Integrante> integranteDoUsuario(Long usuarioId) {
        return integrantes.stream().filter(i -> i.ehUsuario(usuarioId)).findFirst();
    }

    public java.util.Optional<Integrante> integrante(Long integranteId) {
        return integrantes.stream().filter(i -> integranteId != null && integranteId.equals(i.getId())).findFirst();
    }

    /** Coloca uma pessoa da agenda particular de alguém na equipe. Ela não ganha acesso ao projeto. */
    public Integrante adicionarContato(br.edu.aesa.sgc.contato.Contato contato) {
        boolean jaEsta = integrantes.stream()
                .anyMatch(i -> i.getContato() != null && (i.getContato() == contato
                        || (contato.getId() != null && contato.getId().equals(i.getContato().getId()))));
        if (jaEsta) {
            throw new RegraDeNegocioException("Esta pessoa já está na equipe deste projeto.");
        }
        Integrante novo = new Integrante(this, contato);
        integrantes.add(novo);
        return novo;
    }

    /** Tira da equipe uma pessoa sem login. Quem tem login perde o acesso removendo os papéis dele. */
    public void removerContato(Long integranteId) {
        Integrante alvo = integrante(integranteId)
                .orElseThrow(() -> new RegraDeNegocioException("Esta pessoa não está neste projeto."));
        if (alvo.getContato() == null) {
            throw new RegraDeNegocioException("Quem tem cadastro perde o acesso removendo os papéis dele.");
        }
        integrantes.remove(alvo);
    }

    public void editar(String nome, String descricao, LocalDate prazoFinal) {
        this.nome = nome;
        this.descricao = descricao;
        this.prazoFinal = prazoFinal;
    }

    /** Só o criador mexe no projeto em si: dados, orçamento, editais, tarefas, duplicar. */
    public boolean ehCriador(Long usuarioId) {
        return temPapel(usuarioId, Papel.CRIADOR);
    }

    /** Criador e gerente cuidam das pessoas da equipe e dos documentos delas (o gerente, só disso). */
    public boolean ehGestor(Long usuarioId) {
        return temPapel(usuarioId, Papel.CRIADOR) || temPapel(usuarioId, Papel.GERENTE);
    }

    public boolean participa(Long usuarioId) {
        return participacoes.stream().anyMatch(p -> p.getUsuario().getId().equals(usuarioId));
    }

    public boolean temPapel(Long usuarioId, Papel papel) {
        return participacoes.stream()
                .anyMatch(p -> p.getUsuario().getId().equals(usuarioId) && p.getPapel() == papel);
    }

    /** Adiciona uma pessoa ao projeto com um papel. A mesma pessoa pode ter papéis diferentes. */
    public Participacao adicionarPessoa(br.edu.aesa.sgc.usuario.Usuario usuario, Papel papel) {
        boolean jaExiste = participacoes.stream()
                .anyMatch(p -> mesmaPessoa(p.getUsuario(), usuario) && p.getPapel() == papel);
        if (jaExiste) {
            throw new RegraDeNegocioException("Esta pessoa já tem este papel no projeto.");
        }
        Participacao participacao = new Participacao(this, usuario, papel);
        participacoes.add(participacao);
        garantirIntegrante(usuario);
        return participacao;
    }

    /** Tira um papel de uma pessoa. O papel de criador nunca pode ser removido. */
    public void removerParticipacao(Long participacaoId) {
        Participacao alvo = participacoes.stream()
                .filter(p -> participacaoId.equals(p.getId()))
                .findFirst()
                .orElseThrow(() -> new RegraDeNegocioException("Esta participação não existe neste projeto."));
        if (alvo.getPapel() == Papel.CRIADOR) {
            throw new RegraDeNegocioException("O papel de proprietário não pode ser removido.");
        }
        participacoes.remove(alvo);
    }

    private static boolean mesmaPessoa(br.edu.aesa.sgc.usuario.Usuario a, br.edu.aesa.sgc.usuario.Usuario b) {
        return a == b || (a.getId() != null && a.getId().equals(b.getId()));
    }
}
