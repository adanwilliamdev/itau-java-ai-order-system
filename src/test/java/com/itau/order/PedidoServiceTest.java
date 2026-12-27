package com.itau.order;

import com.itau.order.dto.Dtos.*;
import com.itau.order.enums.StatusPedido;
import com.itau.order.enums.TipoFrete;
import com.itau.order.model.Pedido;
import com.itau.order.service.CatalogoService;
import com.itau.order.service.PedidoService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class PedidoServiceTest {
    @Autowired PedidoService service;
    @Autowired CatalogoService catalogo;

    /** Cliente 1 tem R$ 15.000 nos dados iniciais; o produto 2 é o mouse de R$ 150. */
    private NovoPedido novo(long cliente, long produto, int quantidade, String cupom) {
        return new NovoPedido(new ClienteRef(cliente), TipoFrete.EXPRESSO,
                List.of(new NovoItem(produto, quantidade)), cupom, null);
    }

    private static void valor(String esperado, BigDecimal real) {
        assertEquals(0, new BigDecimal(esperado).compareTo(real), "valor obtido: " + real);
    }

    private BigDecimal credito() {
        return catalogo.cliente(1L).getCredito();
    }

    private int estoque() {
        return catalogo.produto(2L).getEstoque();
    }

    @Test
    void usaPrecoDoCatalogoELimitaFrete() {
        Pedido p = service.criar(novo(1, 2, 4, null));
        valor("100", p.getValorFrete());
        valor("700", p.getValorTotal());
    }

    @Test
    void aplicaCupomPercentual() {
        var orcamento = service.simular(novo(1, 2, 2, "bemvindo10"));
        valor("30", orcamento.desconto());
        valor("332.50", orcamento.valorTotal());
    }

    @Test
    void simularNaoMexeNoEstoque() {
        int antes = estoque();
        service.simular(novo(1, 2, 3, null));
        assertEquals(antes, estoque());
    }

    @Test
    void debitaSomenteNoPagamentoEEstornaNoCancelamento() {
        BigDecimal antes = credito();
        int estoqueAntes = estoque();
        Long id = service.criar(novo(1, 2, 1, null)).getId();
        valor(antes.toString(), credito());

        service.avancar(id);
        valor(antes.subtract(new BigDecimal("192.50")).toString(), credito());

        service.cancelar(id);
        valor(antes.toString(), credito());
        assertEquals(estoqueAntes, estoque());
    }

    @Test
    void cancelarPendenteNaoGeraCredito() {
        BigDecimal antes = credito();
        service.cancelar(service.criar(novo(1, 2, 1, null)).getId());
        valor(antes.toString(), credito());
    }

    @Test
    void naoCancelaDuasVezes() {
        Long id = service.criar(novo(1, 2, 1, null)).getId();
        service.cancelar(id);
        assertThrows(IllegalStateException.class, () -> service.cancelar(id));
    }

    @Test
    void recusaDadosInvalidos() {
        assertThrows(IllegalArgumentException.class, () -> service.criar(novo(1, 2, -1, null)));
        assertThrows(IllegalArgumentException.class, () -> service.criar(novo(1, 4, 100, null)));
        assertThrows(IllegalArgumentException.class, () -> service.criar(novo(3, 1, 1, null)));
        assertThrows(IllegalArgumentException.class, () -> service.criar(novo(1, 2, 1, "NAOEXISTE")));
    }

    @Test
    void guardaHistorico() {
        Long id = service.criar(novo(1, 2, 1, null)).getId();
        service.avancar(id);
        var status = service.historico(id).stream().filter(e -> e.getCanal() == null)
                .map(e -> e.getStatus()).toList();
        assertEquals(List.of(StatusPedido.PENDENTE, StatusPedido.PAGO), status);
    }
}
