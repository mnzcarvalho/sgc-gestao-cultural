package br.edu.aesa.sgc.editalpe;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** Registro de cada vez que o sistema buscou editais numa fonte: quando, se deu certo e quantos vieram. */
@Entity
@Table(name = "sincronizacoes_editais")
public class Sincronizacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 40)
    private String fonte;

    @Column(nullable = false, length = 120)
    private String nomeFonte;

    @Column(nullable = false)
    private LocalDateTime quando;

    private boolean sucesso;

    private int recebidos;

    private int novos;

    @Column(length = 500)
    private String mensagem;

    protected Sincronizacao() {
        // exigido pelo JPA
    }

    Sincronizacao(String fonte, String nomeFonte, LocalDateTime quando, boolean sucesso, int recebidos, int novos,
                  String mensagem) {
        this.fonte = fonte;
        this.nomeFonte = nomeFonte;
        this.quando = quando;
        this.sucesso = sucesso;
        this.recebidos = recebidos;
        this.novos = novos;
        this.mensagem = EditalPublico.cortar(mensagem, 500);
    }

    public Long getId() { return id; }
    public String getFonte() { return fonte; }
    public String getNomeFonte() { return nomeFonte; }
    public LocalDateTime getQuando() { return quando; }
    public boolean isSucesso() { return sucesso; }
    public int getRecebidos() { return recebidos; }
    public int getNovos() { return novos; }
    public String getMensagem() { return mensagem; }
}
