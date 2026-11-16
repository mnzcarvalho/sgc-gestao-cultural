package br.edu.aesa.sgc.usuario;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Dados digitados na tela de cadastro. */
public record CadastroForm(
        @NotBlank(message = "Informe seu nome.")
        @Size(max = 120, message = "O nome pode ter no máximo 120 caracteres.")
        String nome,

        @NotBlank(message = "Informe seu e-mail.")
        @Email(message = "E-mail inválido.")
        @Size(max = 160, message = "O e-mail pode ter no máximo 160 caracteres.")
        String email,

        @NotBlank(message = "Informe uma senha.")
        @Size(min = 6, max = 72, message = "A senha precisa ter de 6 a 72 caracteres.")
        String senha) {
}
