package com.itau.order.state;

import com.itau.order.enums.StatusPedido;
import com.itau.order.model.Pedido;

public class PendenteState implements StatePedido {
    @Override
    public void proximoEstado(Pedido pedido) {
        pedido.setStatus(StatusPedido.PAGO);
    }

    @Override
    public void cancelar(Pedido pedido) {
        pedido.setStatus(StatusPedido.CANCELADO);
    }
}
