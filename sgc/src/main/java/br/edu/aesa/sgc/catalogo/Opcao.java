package br.edu.aesa.sgc.catalogo;

import br.edu.aesa.sgc.usuario.Usuario;
import jakarta.persistence.*;

/**
 * Uma função (ex.: Cinegrafista) ou uma categoria de documento (ex.: RG).
 * As opções padrão do sistema não têm dono e ninguém altera; as criadas por uma pessoa pertencem a ela.
 */
@Entity
@Table(name = "opcoes")
public class Opcao {

    public static final int TAMANHO_MAXIMO = 80;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoOpcao tipo;

    @Column(nullable = false, length = TAMANHO_MAXIMO)
    private String nome;

    /** Null = opção padrão do sistema. */
    @ManyToOne
    @JoinColumn(name = "dono_id")
    private Usuario dono;

    protected Opcao() {
        // exigido pelo JPA
    }

    public Opcao(String nome, TipoOpcao tipo, Usuario dono) {
        this.nome = nome;
        this.tipo = tipo;
        this.dono = dono;
    }

    public void renomear(String novoNome) {
        this.nome = novoNome;
    }

    public boolean ehPadrao() {
        return dono == null;
    }

    public boolean ehDe(Long usuarioId) {
        return dono != null && dono.getId() != null && dono.getId().equals(usuarioId);
    }

    public Long getId() { return id; }
    public TipoOpcao getTipo() { return tipo; }
    public String getNome() { return nome; }
    public Usuario getDono() { return dono; }
}
