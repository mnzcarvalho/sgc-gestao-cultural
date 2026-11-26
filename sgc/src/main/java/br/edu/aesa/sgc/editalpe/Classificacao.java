package br.edu.aesa.sgc.editalpe;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deduz do texto do edital o mecanismo de fomento (PNAB, Funcultura, Lei Paulo Gustavo...), a abrangência
 * (estadual ou municipal) e o município. As fontes não trazem esses campos, mas os títulos e órgãos trazem.
 */
record Classificacao(String mecanismo, String abrangencia, String municipio) {

    static final String PNAB = "PNAB";
    static final String FUNCULTURA = "Funcultura";
    static final String LPG = "Lei Paulo Gustavo";
    static final String OUTRO = "Outro";
    static final String ESTADUAL = "Estadual";
    static final String MUNICIPAL = "Municipal";

    private static final Pattern PREFEITURA =
            Pattern.compile("prefeitura (?:municipal )?(?:de |do |da |dos |das )?([\\p{L} ']+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern CULTURA_DE =
            Pattern.compile("cultura (?:de |do |da )([\\p{L} '\\-]+?)(?:/pe|-pe| pe)?$", Pattern.CASE_INSENSITIVE);

    static Classificacao de(EditalImportado e) {
        String tudo = semAcento(String.join(" ", nulo(e.titulo()), nulo(e.descricao()), nulo(e.orgao())));
        String orgao = nulo(e.orgao());
        String orgaoSem = semAcento(orgao);

        String mecanismo;
        if (tudo.contains("funcultura")) {
            mecanismo = FUNCULTURA;
        } else if (tudo.contains("pnab") || tudo.contains("aldir blanc")) {
            mecanismo = PNAB;
        } else if (tudo.contains("paulo gustavo") || tudo.matches(".*\\blpg\\b.*")) {
            mecanismo = LPG;
        } else {
            mecanismo = OUTRO;
        }

        String municipio = null;
        Matcher m = PREFEITURA.matcher(orgao);
        if (m.find()) {
            municipio = titulo(m.group(1));
        } else if (orgaoSem.contains("secretaria executiva de cultura") || orgaoSem.contains("municipal")) {
            Matcher c = CULTURA_DE.matcher(orgao.trim());
            if (c.find()) {
                municipio = titulo(c.group(1));
            }
        }
        if (municipio == null && "MAPA_PAULISTA".equals(e.fonte())) {
            municipio = "Paulista";
        }
        if (municipio == null && "MAPA_PETROLINA".equals(e.fonte())) {
            municipio = "Petrolina";
        }

        boolean estadual = orgaoSem.contains("estado de pernambuco") || orgaoSem.contains("fundarpe")
                || orgaoSem.contains("secult-pe") || orgaoSem.contains("secult pe") || orgaoSem.contains("governo de pernambuco");
        String abrangencia = municipio != null ? MUNICIPAL : estadual ? ESTADUAL : OUTRO;
        return new Classificacao(mecanismo, abrangencia, municipio);
    }

    static String semAcento(String texto) {
        return Normalizer.normalize(nulo(texto), Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    private static String nulo(String s) {
        return s == null ? "" : s;
    }

    /** "ARCOVERDE" -> "Arcoverde"; "são josé do egito" -> "São José do Egito". */
    private static String titulo(String nome) {
        String[] partes = nome.trim().toLowerCase(Locale.ROOT).split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String p : partes) {
            if (p.isEmpty()) {
                continue;
            }
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            boolean conector = p.equals("de") || p.equals("do") || p.equals("da") || p.equals("dos") || p.equals("das");
            sb.append(conector ? p : Character.toUpperCase(p.charAt(0)) + p.substring(1));
        }
        return sb.isEmpty() ? null : sb.toString();
    }
}
