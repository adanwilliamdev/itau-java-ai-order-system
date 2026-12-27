package com.itau.order.exception;

/** Registro inexistente (404). */
public class NaoEncontradoException extends java.util.NoSuchElementException {
    public NaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
