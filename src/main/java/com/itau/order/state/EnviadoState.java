package com.itau.order.state;

import com.itau.order.exception.ConflitoException;
import com.itau.order.enums.StatusPedido;
import com.itau.order.model.Pedido;

public class EnviadoState implements StatePedido {
    @Override
    public void proximoEstado(Pedido pedido) {
        pedido.setStatus(StatusPedido.ENTREGUE);
    }

    @Override
    public void cancelar(Pedido pedido) {
        throw new ConflitoException("Não é possível cancelar pedido já enviado");
    }
}
