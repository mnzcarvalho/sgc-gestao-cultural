package br.edu.aesa.sgc.editalpe;

import java.util.Locale;
import java.util.Set;

/**
 * Muitos editais chegam TODO EM MAIÚSCULAS. Para ler melhor, a tela mostra esses textos com só as iniciais
 * maiúsculas, mantendo siglas (PNAB, LPG, PE...), números e conectivos em minúsculas.
 * Textos que já vêm com minúsculas ficam como estão. O dado gravado nunca é alterado.
 */
final class TextoExibicao {

    private static final Locale PT = Locale.forLanguageTag("pt-BR");

    private static final Set<String> SIGLAS = Set.of("PNAB", "LPG", "PE", "MEI", "CNPJ", "CPF", "SECULT", "SECULT-PE",
            "LGBTQIAPN+", "LGBTQIA+", "PCD", "ONG", "OSC", "MINC", "IPHAN", "UFPE", "UFRPE", "SESC", "SENAC", "TV",
            "II", "III", "IV", "VI", "VII", "VIII", "IX", "XI", "XII", "PJ", "PF", "CEU", "CEUS", "CNDT", "FGTS");

    private static final Set<String> CONECTIVOS = Set.of("de", "da", "do", "das", "dos", "e", "a", "o", "as", "os",
            "em", "no", "na", "nos", "nas", "para", "pra", "com", "por", "ao", "aos", "à", "às", "ou", "um", "uma");

    private TextoExibicao() { }

    static String suavizar(String texto) {
        if (texto == null || !tudoMaiusculo(texto)) {
            return texto;
        }
        String[] palavras = texto.split(" ");
        StringBuilder sb = new StringBuilder(texto.length());
        boolean inicioDeFrase = true;
        for (String p : palavras) {
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append(palavra(p, inicioDeFrase));
            inicioDeFrase = p.endsWith(".") || p.endsWith(":") || p.equals("-") || p.equals("–");
        }
        return sb.toString();
    }

    private static String palavra(String p, boolean inicio) {
        if (p.isEmpty()) {
            return p;
        }
        String limpa = p.replaceAll("^[(\"“']+|[)\"”'.,;:!?]+$", "");
        if (SIGLAS.contains(limpa) || p.chars().anyMatch(Character::isDigit) || limpa.equals("Nº") || limpa.equals("N°")) {
            return p;
        }
        // palavras com hífen: cada parte vira "Pontos-Chave"
        if (p.contains("-") && p.length() > 1) {
            String[] partes = p.split("-", -1);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < partes.length; i++) {
                if (i > 0) {
                    sb.append('-');
                }
                sb.append(palavra(partes[i], inicio && i == 0));
            }
            return sb.toString();
        }
        String minuscula = p.toLowerCase(PT);
        if (!inicio && CONECTIVOS.contains(limpa.toLowerCase(PT))) {
            return minuscula;
        }
        int i = 0;
        while (i < minuscula.length() && !Character.isLetter(minuscula.charAt(i))) {
            i++;
        }
        if (i >= minuscula.length()) {
            return minuscula;
        }
        return minuscula.substring(0, i) + minuscula.substring(i, i + 1).toUpperCase(PT) + minuscula.substring(i + 1);
    }

    /** Verdadeiro quando há letras e nenhuma é minúscula (ignora siglas curtas misturadas no meio). */
    private static boolean tudoMaiusculo(String texto) {
        long letras = texto.chars().filter(Character::isLetter).count();
        // "º" e "ª" (Nº, 1ª) contam como minúsculas para o Java, mas não indicam texto em caixa baixa
        long minusculas = texto.chars().filter(c -> Character.isLowerCase(c) && c != 'º' && c != 'ª').count();
        return letras >= 6 && minusculas == 0;
    }
}
