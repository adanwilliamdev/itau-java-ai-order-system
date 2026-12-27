package com.itau.order.state;

import com.itau.order.model.Pedido;

public interface StatePedido {
    void proximoEstado(Pedido pedido);
    void cancelar(Pedido pedido);
}
