package com.itau.order.repository;

import com.itau.order.model.Evento;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface EventoRepository extends JpaRepository<Evento, Long> {
    List<Evento> findByPedidoIdOrderByIdAsc(Long pedidoId);
    List<Evento> findTop50ByCanalIsNotNullOrderByIdDesc();
}
