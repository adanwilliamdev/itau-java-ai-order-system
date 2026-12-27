package com.itau.order.observer;

import com.itau.order.model.Cliente;
import org.springframework.stereotype.Component;

@Component
public class NotificadorPush implements ObservadorPedido {
    @Override
    public String getTipo() {
        return "PUSH";
    }

    @Override
    public String destino(Cliente cliente) {
        return cliente.getNome();
    }
}
