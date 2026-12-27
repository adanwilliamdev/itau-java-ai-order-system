package com.itau.order.chain;

import com.itau.order.model.Pedido;
import org.springframework.stereotype.Component;

@Component
public class ValidadorPagamento extends ValidadorPedido {
    @Override
    protected void processar(Pedido pedido) {
        if (pedido.getCliente().getCredito().compareTo(pedido.getValorTotal()) < 0) {
            throw new IllegalArgumentException("Cliente sem crédito suficiente para o pedido");
        }
    }
}
