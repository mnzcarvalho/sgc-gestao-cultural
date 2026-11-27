package br.edu.aesa.sgc.comum;

/**
 * Telefone brasileiro no formato que todo mundo lê: (81) 99999-9999 ou (81) 3333-4444.
 * O que não parece telefone brasileiro (número estrangeiro com +, ramal, texto) fica como foi digitado.
 */
public final class Telefone {

    private Telefone() {
    }

    public static String formatar(String texto) {
        if (texto == null) {
            return null;
        }
        String limpo = texto.strip();
        if (limpo.isEmpty()) {
            return null;
        }
        if (limpo.startsWith("+") && !limpo.startsWith("+55")) {
            return limpo;   // estrangeiro: não mexe
        }
        if (!limpo.matches("[0-9+()\\-.\\s]+")) {
            return limpo;   // tem letras (ex.: "ramal 3"): não mexe
        }
        String d = limpo.replaceAll("\\D", "");
        if (d.startsWith("55") && (d.length() == 12 || d.length() == 13)) {
            d = d.substring(2);
        }
        if (d.startsWith("0") && (d.length() == 11 || d.length() == 12)) {
            d = d.substring(1);   // 0 81 ... (prefixo de longa distância)
        }
        return switch (d.length()) {
            case 11 -> "(" + d.substring(0, 2) + ") " + d.substring(2, 7) + "-" + d.substring(7);
            case 10 -> "(" + d.substring(0, 2) + ") " + d.substring(2, 6) + "-" + d.substring(6);
            case 9 -> d.substring(0, 5) + "-" + d.substring(5);
            case 8 -> d.substring(0, 4) + "-" + d.substring(4);
            default -> limpo;
        };
    }
}
