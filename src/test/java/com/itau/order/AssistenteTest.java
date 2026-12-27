package com.itau.order;

import com.itau.order.dto.Dtos.Pergunta;
import com.itau.order.ia.AssistenteIA;
import com.itau.order.ia.FerramentasDaLoja;
import com.itau.order.service.AssistenteService;
import com.itau.order.service.CatalogoService;
import com.itau.order.service.PedidoService;
import com.itau.order.service.RelatorioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

/** Sem modelo de verdade: testa a escolha entre IA e regras, e as ferramentas com o banco. */
@SpringBootTest
class AssistenteTest {
    @MockitoBean AssistenteIA ia;
    @Autowired AssistenteService assistente;
    @Autowired PedidoService pedidos;
    @Autowired CatalogoService catalogo;
    @Autowired RelatorioService relatorios;

    @Test
    void usaARespostaDaIa() {
        when(ia.responder("oi", null)).thenReturn(Optional.of("Olá!"));
        var r = assistente.responder(new Pergunta("oi", null));
        assertEquals("IA", r.intencao());
        assertEquals("Olá!", r.mensagem());
    }

    @Test
    void semIaRespondePorRegras() {
        when(ia.responder("estoque baixo", null)).thenReturn(Optional.empty());
        assertEquals("ESTOQUE_BAIXO", assistente.responder(new Pergunta("estoque baixo", null)).intencao());
    }

    @Test
    void ferramentasConsultamOsDados() {
        var ferramentas = new FerramentasDaLoja(pedidos, catalogo, relatorios, 2L);
        assertEquals(2, ferramentas.listarPedidos(null, null).total());
        assertEquals("Maria Souza", ferramentas.consultarSaldo(null).get(0).cliente());
        assertEquals("Mouse Logitech", ferramentas.buscarProdutos("mouse").get(0).nome());
    }
}
