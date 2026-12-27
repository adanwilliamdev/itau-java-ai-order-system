package com.itau.order.strategy;

import com.itau.order.enums.TipoFrete;
import com.itau.order.model.Pedido;
import java.math.BigDecimal;

public interface CalculoFreteStrategy {
    TipoFrete getTipo();
    BigDecimal calcular(Pedido pedido);
    String getDescricao();
}
