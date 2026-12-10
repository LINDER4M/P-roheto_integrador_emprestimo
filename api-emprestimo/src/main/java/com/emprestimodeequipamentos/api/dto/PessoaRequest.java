package com.emprestimodeequipamentos.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PessoaRequest(
        @NotBlank(message = "informe o nome")
        @Size(max = 100, message = "o nome deve ter no máximo 100 caracteres")
        String nome,

        @NotBlank(message = "informe a matrícula")
        @Size(max = 30, message = "a matrícula deve ter no máximo 30 caracteres")
        String matricula,

        @NotBlank(message = "informe o e-mail")
        @Email(message = "informe um e-mail válido")
        @Size(max = 150, message = "o e-mail deve ter no máximo 150 caracteres")
        String email
) {
}
