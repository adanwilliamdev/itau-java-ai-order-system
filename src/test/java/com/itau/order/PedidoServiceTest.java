package com.itau.order;

import com.itau.order.enums.TipoFrete;
import com.itau.order.model.*;
import com.itau.order.service.PedidoService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class PedidoServiceTest {
    @Autowired PedidoService service;

    private Pedido pedido(int quantidade) {
        Cliente c = new Cliente();
        c.setId(1L);
        ItemPedido i = new ItemPedido();
        i.setProdutoId(2L);
        i.setQuantidade(quantidade);
        i.setPrecoUnitario(0.01);
        Pedido p = new Pedido();
        p.setCliente(c);
        p.setItens(List.of(i));
        p.setTipoFrete(TipoFrete.EXPRESSO);
        return p;
    }

    @Test
    void usaPrecoDoCatalogoELimitaFrete() {
        Pedido p = service.criarPedido(pedido(4));
        assertEquals(100.0, p.getValorFrete());
        assertEquals(700.0, p.getValorTotal());
    }

    @Test
    void recusaQuantidadeNegativa() {
        assertThrows(IllegalArgumentException.class, () -> service.criarPedido(pedido(-1)));
    }

    @Test
    void naoCancelaDuasVezes() {
        Long id = service.criarPedido(pedido(1)).getId();
        service.cancelarPedido(id);
        assertThrows(IllegalStateException.class, () -> service.cancelarPedido(id));
    }
}
