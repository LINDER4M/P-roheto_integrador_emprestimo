package com.emprestimodeequipamentos.api.dto;

public record EquipamentoResponse(
        Long id,
        String nome,
        String tipo,
        boolean disponivel
) {
}
