package com.emprestimodeequipamentos.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UsuarioRequest(
        @NotBlank(message = "informe o nome de usuário")
        @Size(min = 3, max = 50, message = "o nome de usuário deve ter entre 3 e 50 caracteres")
        String nomeUsuario,

        @NotBlank(message = "informe a senha")
        @Size(min = 6, max = 72, message = "a senha deve ter entre 6 e 72 caracteres")
        String senha,

        @NotBlank(message = "selecione o perfil")
        @Pattern(regexp = "(?i)ADMIN|USUARIO", message = "o perfil deve ser ADMIN ou USUARIO")
        String perfil,

        @Size(max = 30, message = "a matrícula deve ter no máximo 30 caracteres")
        String matricula
) {}
