package com.itau.order.repository;

import com.itau.order.model.Pedido;
import org.springframework.data.jpa.repository.JpaRepository;
import com.itau.order.enums.StatusPedido;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.QueryHints;
import jakarta.persistence.QueryHint;

import java.time.LocalDateTime;
import java.util.stream.Stream;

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

    /** Uma linha por status: status, quantidade, soma dos totais. */
    @Query("select p.status, count(p), sum(p.valorTotal) from Pedido p group by p.status")
    List<Object[]> totaisPorStatus();

    /** Uma linha por dia com vendas: dia, quantidade, soma dos totais. */
    @Query("select cast(p.dataCriacao as LocalDate), count(p), sum(p.valorTotal) from Pedido p "
            + "where p.status in :status and p.dataCriacao >= :desde "
            + "group by cast(p.dataCriacao as LocalDate)")
    List<Object[]> totaisPorDia(@Param("status") Collection<StatusPedido> status,
                                @Param("desde") LocalDateTime desde);

    @Query("select i.nomeProduto, sum(i.quantidade) from ItemPedido i where i.pedido.status in :status "
            + "group by i.nomeProduto order by sum(i.quantidade) desc, i.nomeProduto")
    List<Object[]> maisVendidos(@Param("status") Collection<StatusPedido> status, Pageable limite);

    /** Só as colunas do CSV, lidas aos poucos. Precisa de transação aberta. */
    @Query("select p.id, p.dataCriacao, c.nome, p.status, p.tipoFrete, p.cupom, p.valorTotal "
            + "from Pedido p join p.cliente c order by p.id desc")
    @QueryHints(@QueryHint(name = "org.hibernate.fetchSize", value = "500"))
    Stream<Object[]> linhasDoCsv();
}
