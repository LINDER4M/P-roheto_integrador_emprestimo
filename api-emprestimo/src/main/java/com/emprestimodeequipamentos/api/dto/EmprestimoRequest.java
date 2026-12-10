package com.emprestimodeequipamentos.api.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;

/**
 * Corpo aceito em POST/PUT /emprestimos.
 * Informe pessoaId (UUID) OU matricula; a matricula e o que o front-end usa.
 */
public record EmprestimoRequest(
        @NotNull(message = "informe o equipamentoId")
        Long equipamentoId,

        String pessoaId,

        String matricula,

        @NotNull(message = "informe a dataEmprestimo")
        @PastOrPresent(message = "a data do empréstimo não pode estar no futuro")
        LocalDate dataEmprestimo,

        @NotNull(message = "informe o prazoDevolucao")
        LocalDate prazoDevolucao,

        Boolean devolvido
) {
}
