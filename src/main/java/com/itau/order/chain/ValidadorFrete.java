package com.itau.order.chain;

import com.itau.order.enums.TipoFrete;
import com.itau.order.model.Pedido;
import org.springframework.stereotype.Component;

@Component
public class ValidadorFrete extends ValidadorPedido {
    @Override
    protected void processar(Pedido pedido) {
        var teto = pedido.getTipoFrete() == TipoFrete.EXPRESSO ? 100
                : pedido.getTipoFrete() == TipoFrete.ECONOMICO ? 50 : 0;
        if (pedido.getValorFrete().signum() < 0 || pedido.getValorFrete().doubleValue() > teto) {
            throw new IllegalArgumentException("Valor de frete inválido");
        }
    }
}
