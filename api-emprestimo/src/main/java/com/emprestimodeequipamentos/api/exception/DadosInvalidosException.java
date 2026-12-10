package com.emprestimodeequipamentos.api.exception;

/** Dados sintaticamente validos, mas inconsistentes (HTTP 400). */
public class DadosInvalidosException extends RuntimeException {
    public DadosInvalidosException(String mensagem) {
        super(mensagem);
    }
}
