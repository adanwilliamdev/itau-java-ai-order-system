package com.itau.order.strategy;

import com.itau.order.enums.TipoFrete;
import com.itau.order.model.ItemPedido;
import com.itau.order.model.Pedido;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class FreteEconomicoStrategy implements CalculoFreteStrategy {
    @Override
    public TipoFrete getTipo() {
        return TipoFrete.ECONOMICO;
    }

    @Override
    public BigDecimal calcular(Pedido pedido) {
        int unidades = pedido.getItens().stream().mapToInt(ItemPedido::getQuantidade).sum();
        // 5 kg por unidade, R$ 1 por kg e 15 km a R$ 0,30; teto de R$ 50
        return BigDecimal.valueOf(Math.min(unidades * 5L + 4.5, 50)).setScale(2);
    }

    @Override
    public String getDescricao() {
        return "Entrega em 5 a 7 dias úteis";
    }
}
