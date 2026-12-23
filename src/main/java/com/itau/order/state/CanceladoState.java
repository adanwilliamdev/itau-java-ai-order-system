package com.itau.order.state;

import com.itau.order.model.Pedido;
import com.itau.order.enums.StatusPedido;

public class CanceladoState implements StatePedido {
    @Override
    public void proximoEstado(Pedido pedido) {
        throw new IllegalStateException("Pedido cancelado não pode mudar de estado");
    }

    @Override
    public void cancelar(Pedido pedido) {
        throw new IllegalStateException("Pedido já está cancelado");
    }

    @Override
    public StatusPedido getStatus() {
        return StatusPedido.CANCELADO;
    }
}