package com.itau.order.strategy;

import com.itau.order.enums.TipoFrete;
import com.itau.order.model.Pedido;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class RetiradaLojaStrategy implements CalculoFreteStrategy {
    @Override
    public TipoFrete getTipo() {
        return TipoFrete.RETIRADA_LOJA;
    }

    @Override
    public BigDecimal calcular(Pedido pedido) {
        return BigDecimal.ZERO.setScale(2);
    }

    @Override
    public String getDescricao() {
        return "Retire na loja, sem custo";
    }
}
