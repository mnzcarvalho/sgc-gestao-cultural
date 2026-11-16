package br.edu.aesa.sgc.contato;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Dados digitados ao cadastrar ou editar uma pessoa da agenda. Só o nome é obrigatório. */
public record ContatoForm(
        @NotBlank(message = "Informe o nome da pessoa.")
        @Size(max = 120, message = "O nome pode ter no máximo 120 caracteres.")
        String nome,

        @Email(message = "E-mail inválido.")
        @Size(max = 160, message = "O e-mail pode ter no máximo 160 caracteres.")
        String email,

        @Size(max = 40, message = "O telefone pode ter no máximo 40 caracteres.")
        String telefone,

        @Size(max = 400, message = "A observação pode ter no máximo 400 caracteres.")
        String observacao) {

    public static ContatoForm vazio() {
        return new ContatoForm("", "", "", "");
    }

    public static ContatoForm de(Contato c) {
        return new ContatoForm(c.getNome(), c.getEmail(), c.getTelefone(), c.getObservacao());
    }
}
