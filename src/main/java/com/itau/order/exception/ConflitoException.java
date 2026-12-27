package com.itau.order.exception;

/** Regra de negócio violada pelo estado atual (409). */
public class ConflitoException extends IllegalStateException {
    public ConflitoException(String mensagem) {
        super(mensagem);
    }
}
