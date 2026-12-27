package com.itau.order.chain;

import com.itau.order.model.Pedido;

public abstract class ValidadorPedido {
    private ValidadorPedido proximo;

    public void setProximo(ValidadorPedido proximo) {
        this.proximo = proximo;
    }

    /** Lança IllegalArgumentException no primeiro elo que recusar o pedido. */
    public void validar(Pedido pedido) {
        processar(pedido);
        if (proximo != null) {
            proximo.validar(pedido);
        }
    }

    protected abstract void processar(Pedido pedido);
}
