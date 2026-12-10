package com.emprestimodeequipamentos.api.exception;

/** Conflito com o estado atual do recurso (HTTP 409). */
public class RegraDeNegocioException extends RuntimeException {
    public RegraDeNegocioException(String mensagem) {
        super(mensagem);
    }
}
