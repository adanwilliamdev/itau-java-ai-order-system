package com.itau.order.observer;

import com.itau.order.model.Cliente;
import org.springframework.stereotype.Component;

@Component
public class NotificadorSMS implements ObservadorPedido {
    @Override
    public String getTipo() {
        return "SMS";
    }

    @Override
    public String destino(Cliente cliente) {
        return cliente.getTelefone();
    }
}
