package com.itau.order.observer;

import com.itau.order.model.Evento;
import com.itau.order.repository.EventoRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Instant;
import java.util.List;

/**
 * Grava o histórico e uma notificação (simulada) por canal que o cliente aceita.
 * Roda antes do commit: se falhar, a mudança do pedido também é desfeita.
 */
@Component
public class RegistroDeEventos {
    private final EventoRepository eventos;
    private final List<ObservadorPedido> observadores;

    public RegistroDeEventos(EventoRepository eventos, List<ObservadorPedido> observadores) {
        this.eventos = eventos;
        this.observadores = observadores;
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void aoAtualizar(PedidoAtualizado atualizado) {
        eventos.save(evento(atualizado, null, null));
        var cliente = atualizado.pedido().getCliente();
        observadores.stream()
                .filter(o -> cliente.getPreferenciasNotificacao().contains(o.getTipo()))
                .forEach(o -> eventos.save(evento(atualizado, o.getTipo(), o.destino(cliente))));
    }

    private Evento evento(PedidoAtualizado atualizado, String canal, String destino) {
        var e = new Evento();
        e.setPedidoId(atualizado.pedido().getId());
        e.setStatus(atualizado.status());
        e.setMensagem(atualizado.mensagem());
        e.setCanal(canal);
        e.setDestino(destino);
        e.setQuando(Instant.now());
        return e;
    }
}
