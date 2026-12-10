package com.emprestimodeequipamentos.api.dto;

import java.time.LocalDate;

public record EmprestimoResponse(
        Long id,
        Long equipamentoId,
        String equipamentoNome,
        String pessoaId,
        String pessoaNome,
        String matricula,
        LocalDate dataEmprestimo,
        LocalDate prazoDevolucao,
        boolean devolvido,
        boolean atrasado
) {
}
