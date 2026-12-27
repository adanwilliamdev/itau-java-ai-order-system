package com.itau.order.state;

import com.itau.order.enums.StatusPedido;
import com.itau.order.model.Pedido;

public class PagoState implements StatePedido {
    @Override
    public void proximoEstado(Pedido pedido) {
        pedido.setStatus(StatusPedido.ENVIADO);
    }

    @Override
    public void cancelar(Pedido pedido) {
        pedido.setStatus(StatusPedido.CANCELADO);
    }
}
