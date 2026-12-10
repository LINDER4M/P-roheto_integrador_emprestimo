package com.emprestimodeequipamentos.api.exception;

/** Usuario autenticado sem permissao para o recurso (HTTP 403). */
public class AcessoNegadoException extends RuntimeException {
    public AcessoNegadoException(String mensagem) {
        super(mensagem);
    }
}
