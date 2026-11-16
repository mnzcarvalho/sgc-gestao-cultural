package br.edu.aesa.sgc.comum;

import java.text.Normalizer;
import java.util.Locale;

/** Pequenas utilidades para comparar textos digitados por pessoas. */
public final class Texto {

    private Texto() { }

    /** Tira acentos, espaços repetidos e diferença de maiúsculas: "Currículo  Vitae" vira "curriculo vitae". */
    public static String normalizar(String texto) {
        String semAcento = Normalizer.normalize(texto == null ? "" : texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return semAcento.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    /** Tira espaços das pontas e junta espaços repetidos, mantendo maiúsculas e acentos. */
    public static String limpar(String texto) {
        return texto == null ? "" : texto.trim().replaceAll("\\s+", " ");
    }
}
