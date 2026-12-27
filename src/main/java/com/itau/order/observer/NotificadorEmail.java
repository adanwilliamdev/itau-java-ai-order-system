package com.itau.order.observer;

import com.itau.order.model.Cliente;
import org.springframework.stereotype.Component;

@Component
public class NotificadorEmail implements ObservadorPedido {
    @Override
    public String getTipo() {
        return "EMAIL";
    }

    @Override
    public String destino(Cliente cliente) {
        return cliente.getEmail();
    }
}
