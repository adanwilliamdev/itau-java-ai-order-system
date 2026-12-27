package com.itau.order.repository;

import com.itau.order.model.Pedido;
import org.springframework.data.jpa.repository.JpaRepository;
import com.itau.order.enums.StatusPedido;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface PedidoRepository extends JpaRepository<Pedido, Long> {
    List<Pedido> findAllByOrderByIdDesc();

    /** Sem parâmetros nulos: o PostgreSQL não consegue inferir o tipo de um null solto. */
    @Query("select p from Pedido p where p.status in :status "
            + "and p.cliente.id between :clienteDe and :clienteAte "
            + "and (lower(p.cliente.nome) like :termo or p.id = :numero)")
    Page<Pedido> buscar(@Param("status") Collection<StatusPedido> status,
                        @Param("clienteDe") Long clienteDe, @Param("clienteAte") Long clienteAte,
                        @Param("termo") String termo, @Param("numero") Long numero, Pageable pagina);
}
