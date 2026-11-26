package br.edu.aesa.sgc.edital;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/** Dados digitados ao cadastrar ou editar um edital. Os documentos exigidos vêm um por linha. */
public record EditalForm(
        @NotBlank(message = "Informe o nome do edital.")
        @Size(max = 160, message = "O nome pode ter no máximo 160 caracteres.")
        String nome,

        @Size(max = 160, message = "O órgão pode ter no máximo 160 caracteres.")
        String orgao,

        @NotNull(message = "Informe o prazo de inscrição.")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate prazoInscricao,

        @Pattern(regexp = "^$|^https?://\\S+$", message = "O link precisa começar com http:// ou https://")
        @Size(max = 500, message = "O link pode ter no máximo 500 caracteres.")
        String link,

        @Size(max = 4000, message = "A lista de documentos está grande demais.")
        String documentosExigidos) {

    /** Cada linha vira um documento exigido, e cada um cabe em 160 caracteres. */
    @jakarta.validation.constraints.AssertTrue(message = "Cada documento exigido pode ter no máximo 160 caracteres.")
    public boolean isLinhasValidas() {
        return documentosExigidos == null || java.util.Arrays.stream(documentosExigidos.split("\\R"))
                .allMatch(l -> l.trim().length() <= 160);
    }

    public static EditalForm vazio() {
        return new EditalForm("", "", null, "", "");
    }

    /** Pré-preenche com um edital público. Prazo que já passou (ou fluxo contínuo) fica em branco para a pessoa decidir. */
    public static EditalForm dePublico(br.edu.aesa.sgc.editalpe.EditalPublico p, LocalDate hoje) {
        LocalDate prazo = p.getInscricoesAte() == null ? null : p.getInscricoesAte().toLocalDate();
        if (prazo != null && prazo.isBefore(hoje)) {
            prazo = null;
        }
        return new EditalForm(cortar(p.getTitulo(), 160), cortar(p.getOrgao(), 160), prazo,
                p.getLink() == null || p.getLink().length() > 500 ? "" : p.getLink(), "");
    }

    private static String cortar(String s, int max) {
        return s == null ? "" : s.length() <= max ? s : s.substring(0, max);
    }

    public static EditalForm de(Edital e) {
        return new EditalForm(e.getNome(), e.getOrgao(), e.getPrazoInscricao(), e.getLink(),
                String.join("\n", e.getDocumentosExigidos()));
    }
}
