package br.edu.aesa.sgc.editalpe;

/** Situação das inscrições de um edital público em relação a agora. */
public enum SituacaoEdital {
    ABERTA("Inscrições abertas", "ok"),
    ENCERRANDO("Encerra em breve", "aviso"),
    CONTINUO("Fluxo contínuo", "ok"),
    FUTURA("Abre em breve", ""),
    ENCERRADA("Encerrado", "");

    /** Quantos dias antes do fim o edital passa a "encerra em breve". */
    public static final int DIAS_ENCERRANDO = 7;

    private final String rotulo;
    private final String css;

    SituacaoEdital(String rotulo, String css) {
        this.rotulo = rotulo;
        this.css = css;
    }

    public String getRotulo() { return rotulo; }
    public String getCss() { return css; }

    public boolean inscricoesAbertas() {
        return this == ABERTA || this == ENCERRANDO || this == CONTINUO;
    }
}
