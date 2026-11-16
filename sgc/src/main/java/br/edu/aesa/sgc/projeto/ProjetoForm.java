package br.edu.aesa.sgc.projeto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/** Dados digitados ao criar ou editar um projeto. */
public record ProjetoForm(
        @NotBlank(message = "Informe o nome do projeto.")
        @Size(max = 120, message = "O nome pode ter no máximo 120 caracteres.")
        String nome,

        @Size(max = 2000, message = "A descrição pode ter no máximo 2000 caracteres.")
        String descricao,

        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate prazoFinal) {

    public static ProjetoForm vazio() {
        return new ProjetoForm("", "", null);
    }

    public static ProjetoForm de(Projeto p) {
        return new ProjetoForm(p.getNome(), p.getDescricao(), p.getPrazoFinal());
    }
}
