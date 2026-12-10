package com.emprestimodeequipamentos.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Dados da pessoa e da conta de acesso criada junto com ela. */
public record PessoaCadastroRequest(
        @NotBlank(message = "informe o nome")
        @Size(max = 100, message = "o nome deve ter no máximo 100 caracteres")
        String nome,

        @NotBlank(message = "informe a matrícula")
        @Size(max = 30, message = "a matrícula deve ter no máximo 30 caracteres")
        String matricula,

        @NotBlank(message = "informe o e-mail")
        @Email(message = "informe um e-mail válido")
        @Size(max = 150, message = "o e-mail deve ter no máximo 150 caracteres")
        String email,

        @NotBlank(message = "informe o nome de usuário")
        @Size(min = 3, max = 50, message = "o nome de usuário deve ter entre 3 e 50 caracteres")
        String nomeUsuario,

        @NotBlank(message = "informe a senha")
        @Size(min = 6, max = 72, message = "a senha deve ter entre 6 e 72 caracteres")
        String senha
) {}
