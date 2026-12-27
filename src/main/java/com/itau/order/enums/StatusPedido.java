package com.itau.order.enums;

import com.itau.order.state.*;

public enum StatusPedido {
    PENDENTE("Aguardando pagamento"),
    PAGO("Pagamento confirmado"),
    ENVIADO("Pedido enviado"),
    ENTREGUE("Pedido entregue"),
    CANCELADO("Pedido cancelado");

    private final String descricao;

    StatusPedido(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }

    public StatePedido estado() {
        return switch (this) {
            case PENDENTE -> new PendenteState();
            case PAGO -> new PagoState();
            case ENVIADO -> new EnviadoState();
            case ENTREGUE -> new EntregueState();
            case CANCELADO -> new CanceladoState();
        };
    }
}
