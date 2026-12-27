package com.itau.order.observer;

import com.itau.order.enums.StatusPedido;
import com.itau.order.model.Pedido;

/** Publicado a cada mudança de um pedido. */
public record PedidoAtualizado(Pedido pedido, StatusPedido status, String mensagem) {}
