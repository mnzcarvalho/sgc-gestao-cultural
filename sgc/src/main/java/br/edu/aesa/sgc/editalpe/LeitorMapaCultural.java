package br.edu.aesa.sgc.editalpe;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Converte a resposta JSON da API "opportunity/find" do Mapas Culturais em editais do sistema.
 * Formato das datas: {"date":"2026-11-27 23:59:00.000000","timezone":"America/Recife"}.
 * Datas de fim no ano 2100 ou depois são o jeito da plataforma de dizer "fluxo contínuo".
 */
final class LeitorMapaCultural {

    static final ZoneId RECIFE = ZoneId.of("America/Recife");
    private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss[.SSSSSS]");
    private static final int ANO_SEM_FIM = 2100;

    private final ObjectMapper json = new ObjectMapper();

    List<EditalImportado> ler(String corpo, String fonte) {
        try {
            JsonNode raiz = json.readTree(corpo);
            List<EditalImportado> lista = new ArrayList<>();
            if (raiz == null || !raiz.isArray()) {
                return lista;
            }
            for (JsonNode n : raiz) {
                EditalImportado e = converter(n, fonte);
                if (e != null) {
                    lista.add(e);
                }
            }
            return lista;
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Resposta inválida da fonte " + fonte + ": " + e.getMessage(), e);
        }
    }

    /** Lê o cabeçalho "api-metadata" ({"numPages":3,...}). Sem ele, considera uma página só. */
    int paginas(String metadados) {
        if (metadados == null || metadados.isBlank()) {
            return 1;
        }
        try {
            return Math.max(1, json.readTree(metadados).path("numPages").asInt(1));
        } catch (java.io.IOException e) {
            return 1;
        }
    }

    private EditalImportado converter(JsonNode n, String fonte) {
        String id = texto(n.get("id"));
        String nome = texto(n.get("name"));
        if (id == null || nome == null) {
            return null;
        }
        LocalDateTime desde = data(n.get("registrationFrom"));
        LocalDateTime ate = data(n.get("registrationTo"));
        // fluxo contínuo de verdade: sem data de fim (hasEndDate=false) ou com a data "fictícia" de 2100+.
        // Com hasEndDate=true a plataforma encerra mesmo na data de registrationTo.
        boolean semFim = n.path("isContinuousFlow").asBoolean(false) && !n.path("hasEndDate").asBoolean(true);
        boolean continuo = semFim || ate == null && n.path("isContinuousFlow").asBoolean(false)
                || (ate != null && ate.getYear() >= ANO_SEM_FIM);
        if (semFim) {
            ate = null;
        }
        if (ate != null && ate.getYear() >= ANO_SEM_FIM) {
            ate = null;
        }
        String orgao = texto(n.path("owner").get("name"));
        if (orgao == null) {
            orgao = texto(n.path("ownerEntity").get("name"));
        }
        String descricao = texto(n.get("shortDescription"));
        if (descricao == null) {
            descricao = texto(n.get("longDescription"));
        }
        return new EditalImportado(fonte, id, limparEspacos(nome), limparEspacos(orgao), descricao,
                lista(n.path("terms").get("area")), texto(n.path("type").get("name")),
                lista(n.get("registrationProponentTypes")), desde, ate, continuo,
                valor(n.get("totalResource")), inteiro(n.get("vacancies")), texto(n.get("singleUrl")));
    }

    static LocalDateTime data(JsonNode no) {
        if (no == null || no.isNull()) {
            return null;
        }
        String texto = no.isTextual() ? no.asText() : texto(no.get("date"));
        if (texto == null) {
            return null;
        }
        try {
            LocalDateTime local = LocalDateTime.parse(texto.length() > 26 ? texto.substring(0, 26) : texto, FORMATO);
            String zona = no.isObject() ? texto(no.get("timezone")) : null;
            if (zona == null) {
                return local;
            }
            return local.atZone(ZoneId.of(zona)).withZoneSameInstant(RECIFE).toLocalDateTime();
        } catch (RuntimeException e) {
            return null; // data em formato inesperado: melhor ficar sem do que derrubar a sincronização
        }
    }

    private static List<String> lista(JsonNode no) {
        List<String> itens = new ArrayList<>();
        if (no != null && no.isArray()) {
            for (JsonNode x : no) {
                String t = texto(x);
                if (t != null && !itens.contains(t)) {
                    itens.add(t);
                }
            }
        } else if (no != null && no.isObject()) {
            // algumas instâncias mandam {"1":"Pessoa Física",...}
            no.elements().forEachRemaining(x -> {
                String t = texto(x);
                if (t != null && !itens.contains(t)) {
                    itens.add(t);
                }
            });
        }
        return itens;
    }

    private static BigDecimal valor(JsonNode no) {
        String t = texto(no);
        if (t == null) {
            return null;
        }
        try {
            BigDecimal v = new BigDecimal(t.replace(",", "."));
            return v.signum() > 0 ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Integer inteiro(JsonNode no) {
        if (no == null || no.isNull()) {
            return null;
        }
        int v = no.isNumber() ? no.asInt() : parse(no.asText());
        return v > 0 ? v : null;
    }

    private static int parse(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String texto(JsonNode no) {
        if (no == null || no.isNull() || no.isMissingNode()) {
            return null;
        }
        String t = no.asText().strip();
        return t.isEmpty() ? null : t;
    }

    private static String limparEspacos(String s) {
        return s == null ? null : s.replaceAll("\\s+", " ").strip();
    }
}
