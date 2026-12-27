package com.itau.order.state;

import com.itau.order.enums.StatusPedido;
import com.itau.order.model.Pedido;

public class CanceladoState implements StatePedido {
    @Override
    public void proximoEstado(Pedido pedido) {
        throw new IllegalStateException("Pedido cancelado não pode mudar de estado");
    }

    @Override
    public void cancelar(Pedido pedido) {
        throw new IllegalStateException("Pedido já está cancelado");
    }
}
