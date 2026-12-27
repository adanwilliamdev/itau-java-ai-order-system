package com.itau.order.config;

import com.itau.order.dto.Dtos.*;
import com.itau.order.enums.TipoCupom;
import com.itau.order.enums.TipoFrete;
import com.itau.order.service.CatalogoService;
import com.itau.order.service.PedidoService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/** Popula o banco na primeira execução, para a tela não abrir vazia. */
@Component
@Profile("demo")
public class DadosIniciais implements CommandLineRunner {
    private final CatalogoService catalogo;
    private final PedidoService pedidos;

    public DadosIniciais(CatalogoService catalogo, PedidoService pedidos) {
        this.catalogo = catalogo;
        this.pedidos = pedidos;
    }

    @Override
    public void run(String... args) {
        if (!catalogo.produtos().isEmpty()) {
            return;
        }
        produto("Notebook Dell", "Computadores", "4500", 100);
        produto("Mouse Logitech", "Periféricos", "150", 50);
        produto("Teclado", "Periféricos", "300", 25);
        produto("Monitor", "Monitores", "1200", 4);
        produto("Headset", "Áudio", "250", 30);

        cliente("João Silva", "joao@email.com", "15000", "EMAIL", "SMS");
        cliente("Maria Souza", "maria@email.com", "8000", "PUSH");
        cliente("Carlos Lima", "carlos@email.com", "500", "EMAIL");

        catalogo.criarCupom(new CupomForm("BEMVINDO10", TipoCupom.PERCENTUAL, new BigDecimal("10")));
        catalogo.criarCupom(new CupomForm("MENOS50", TipoCupom.VALOR_FIXO, new BigDecimal("50")));
        catalogo.criarCupom(new CupomForm("FRETEGRATIS", TipoCupom.FRETE_GRATIS, null));

        pedido(1L, 1L, 1, TipoFrete.EXPRESSO, 3);
        pedido(2L, 4L, 2, TipoFrete.ECONOMICO, 2);
        pedido(1L, 2L, 3, TipoFrete.RETIRADA_LOJA, 1);
        pedido(2L, 5L, 1, TipoFrete.ECONOMICO, 0);
    }

    private void produto(String nome, String categoria, String preco, int estoque) {
        catalogo.salvarProduto(null, new ProdutoForm(nome, categoria, new BigDecimal(preco), estoque, true, null));
    }

    private void cliente(String nome, String email, String credito, String... canais) {
        catalogo.salvarCliente(null, new ClienteForm(nome, email, "11999999999",
                new BigDecimal(credito), List.of(canais)));
    }

    private void pedido(Long cliente, Long produto, int quantidade, TipoFrete frete, int avancos) {
        var novo = pedidos.criar(new NovoPedido(new ClienteRef(cliente), frete,
                List.of(new NovoItem(produto, quantidade)), null, null));
        for (int i = 0; i < avancos; i++) {
            pedidos.avancar(novo.getId());
        }
    }
}
