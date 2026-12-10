package com.emprestimodeequipamentos.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EquipamentoRequest(
        @NotBlank(message = "informe o nome")
        @Size(max = 100, message = "o nome deve ter no máximo 100 caracteres")
        String nome,

        @NotBlank(message = "informe o tipo")
        @Size(max = 50, message = "o tipo deve ter no máximo 50 caracteres")
        String tipo,

        Boolean disponivel
) {
}
