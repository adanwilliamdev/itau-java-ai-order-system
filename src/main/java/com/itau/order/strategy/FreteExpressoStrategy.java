package com.itau.order.strategy;

import com.itau.order.enums.TipoFrete;
import com.itau.order.model.ItemPedido;
import com.itau.order.model.Pedido;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class FreteExpressoStrategy implements CalculoFreteStrategy {
    @Override
    public TipoFrete getTipo() {
        return TipoFrete.EXPRESSO;
    }

    @Override
    public BigDecimal calcular(Pedido pedido) {
        int unidades = pedido.getItens().stream().mapToInt(ItemPedido::getQuantidade).sum();
        // 10 kg por unidade, R$ 2 por kg, 15 km a R$ 0,50 e taxa de R$ 15; teto de R$ 100
        return BigDecimal.valueOf(Math.min(unidades * 20L + 22.5, 100)).setScale(2);
    }

    @Override
    public String getDescricao() {
        return "Entrega em 24h";
    }
}
