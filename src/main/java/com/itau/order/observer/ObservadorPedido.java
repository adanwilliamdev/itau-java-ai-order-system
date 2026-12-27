package com.itau.order.observer;

import com.itau.order.model.Cliente;

public interface ObservadorPedido {
    /** Canal usado nas preferências do cliente: EMAIL, SMS ou PUSH. */
    String getTipo();

    /** Para onde a notificação (simulada) vai. */
    String destino(Cliente cliente);
}
