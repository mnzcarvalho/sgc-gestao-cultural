package br.edu.aesa.sgc.edital;

import br.edu.aesa.sgc.documento.Documento;

import java.text.Normalizer;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/**
 * Compara os documentos que o edital exige com os documentos já enviados no projeto.
 * Um documento serve se o tipo for igual ao exigido (sem diferenciar maiúsculas e acentos)
 * e se continuar válido até o prazo de inscrição.
 */
public final class Conferencia {

    public enum Situacao {
        OK("Enviado", "ok"),
        VENCE_ANTES_DO_PRAZO("Vence antes do prazo", "aviso"),
        FALTANDO("Faltando", "perigo");

        private final String rotulo;
        private final String css;

        Situacao(String rotulo, String css) {
            this.rotulo = rotulo;
            this.css = css;
        }

        public String getRotulo() { return rotulo; }
        public String getCss() { return css; }
    }

    public record Item(String exigido, Situacao situacao, List<Documento> encontrados) { }

    public record Resultado(List<Item> itens) {
        public boolean pronto() {
            return itens.stream().allMatch(i -> i.situacao() == Situacao.OK);
        }

        public long quantos(Situacao situacao) {
            return itens.stream().filter(i -> i.situacao() == situacao).count();
        }
    }

    private Conferencia() { }

    public static Resultado conferir(List<String> exigidos, LocalDate prazoInscricao, List<Documento> documentosDoProjeto) {
        List<Item> itens = exigidos.stream().map(exigido -> {
            String chave = normalizar(exigido);
            List<Documento> encontrados = documentosDoProjeto.stream()
                    .filter(d -> normalizar(d.getTipo()).equals(chave))
                    .toList();
            boolean algumValido = encontrados.stream().anyMatch(d -> validoAte(d, prazoInscricao));
            Situacao situacao = algumValido ? Situacao.OK
                    : encontrados.isEmpty() ? Situacao.FALTANDO : Situacao.VENCE_ANTES_DO_PRAZO;
            return new Item(exigido, situacao, encontrados);
        }).toList();
        return new Resultado(itens);
    }

    private static boolean validoAte(Documento d, LocalDate data) {
        return d.getValidade() == null || !d.getValidade().isBefore(data);
    }

    static String normalizar(String texto) {
        String semAcento = Normalizer.normalize(texto == null ? "" : texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return semAcento.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
