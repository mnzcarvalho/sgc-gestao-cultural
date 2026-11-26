package br.edu.aesa.sgc.edital;

/**
 * Em que pé está a participação do projeto num edital, do interesse até a prestação de contas.
 * Segue as fases dos editais de fomento (Decreto 11.453/2023): inscrição, resultado, recurso, habilitação,
 * execução e relatório final.
 */
public enum StatusInscricao {
    INTERESSE("Interesse", ""),
    PREPARANDO("Preparando inscrição", "aviso"),
    INSCRITO("Inscrito", "ok"),
    EM_RECURSO("Em recurso", "aviso"),
    CONTEMPLADO("Contemplado", "ok"),
    SUPLENTE("Suplente", "aviso"),
    NAO_CONTEMPLADO("Não contemplado", "perigo"),
    EM_EXECUCAO("Em execução", "ok"),
    PRESTANDO_CONTAS("Prestação de contas", "aviso"),
    CONCLUIDO("Concluído", "");

    private final String rotulo;
    private final String css;

    StatusInscricao(String rotulo, String css) {
        this.rotulo = rotulo;
        this.css = css;
    }

    public String getRotulo() { return rotulo; }
    public String getCss() { return css; }

    /**
     * Posição no trilho de etapas da tela. Recurso, suplente e não contemplado param no nível "Inscrito"
     * (o projeto não avançou para a execução).
     */
    public int nivel() {
        return switch (this) {
            case INTERESSE -> 0;
            case PREPARANDO -> 1;
            case INSCRITO, EM_RECURSO, SUPLENTE, NAO_CONTEMPLADO -> 2;
            case CONTEMPLADO -> 3;
            case EM_EXECUCAO -> 4;
            case PRESTANDO_CONTAS -> 5;
            case CONCLUIDO -> 6;
        };
    }

    /** Aparece como degrau do trilho (os desvios aparecem só no selo). */
    public boolean noTrilho() {
        return this != EM_RECURSO && this != SUPLENTE && this != NAO_CONTEMPLADO;
    }

    /** Antes de se inscrever, o prazo de inscrição importa; depois, não gera mais alerta. */
    public boolean antesDaInscricao() {
        return this == INTERESSE || this == PREPARANDO;
    }
}
