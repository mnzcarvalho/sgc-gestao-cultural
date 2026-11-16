package br.edu.aesa.sgc.comum;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Como está uma data de prazo ou de validade em relação a hoje. Usado em documentos, editais e projetos. */
public enum SituacaoPrazo {
    SEM_PRAZO("Sem prazo", "ok"),
    EM_DIA("Em dia", "ok"),
    PROXIMO("Vence em breve", "aviso"),
    VENCIDO("Vencido", "perigo");

    /** Quantos dias antes do vencimento o sistema começa a avisar. */
    public static final int DIAS_DE_AVISO = 30;

    private final String rotulo;
    private final String css;

    SituacaoPrazo(String rotulo, String css) {
        this.rotulo = rotulo;
        this.css = css;
    }

    public String getRotulo() { return rotulo; }
    public String getCss() { return css; }

    public static SituacaoPrazo de(LocalDate data, LocalDate hoje) {
        if (data == null) {
            return SEM_PRAZO;
        }
        if (data.isBefore(hoje)) {
            return VENCIDO;
        }
        if (ChronoUnit.DAYS.between(hoje, data) <= DIAS_DE_AVISO) {
            return PROXIMO;
        }
        return EM_DIA;
    }
}
