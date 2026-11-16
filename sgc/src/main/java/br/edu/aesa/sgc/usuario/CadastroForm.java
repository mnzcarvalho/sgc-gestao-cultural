package br.edu.aesa.sgc.usuario;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Dados digitados na tela de cadastro. */
public record CadastroForm(
        @NotBlank(message = "Informe seu nome.")
        String nome,

        @NotBlank(message = "Informe seu e-mail.")
        @Email(message = "E-mail inválido.")
        String email,

        @NotBlank(message = "Informe uma senha.")
        @Size(min = 6, message = "A senha precisa ter pelo menos 6 caracteres.")
        String senha) {
}
