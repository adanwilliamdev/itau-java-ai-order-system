package com.itau.order.ia;

import com.itau.order.enums.StatusPedido;
import com.itau.order.model.Pedido;
import com.itau.order.service.CatalogoService;
import com.itau.order.service.PedidoService;
import com.itau.order.service.RelatorioService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.math.BigDecimal;
import java.util.List;

/**
 * O que o modelo pode consultar. Tudo é somente leitura, e e-mail, telefone e observações
 * ficam de fora para não irem ao modelo. Uma instância por pergunta.
 */
public class FerramentasDaLoja {
    private static final int LIMITE = 10;

    private final PedidoService pedidos;
    private final CatalogoService catalogo;
    private final RelatorioService relatorios;
    private final Long clienteSelecionado;

    public FerramentasDaLoja(PedidoService pedidos, CatalogoService catalogo, RelatorioService relatorios,
                             Long clienteSelecionado) {
        this.pedidos = pedidos;
        this.catalogo = catalogo;
        this.relatorios = relatorios;
        this.clienteSelecionado = clienteSelecionado;
    }

    public record ResumoPedido(Long numero, String cliente, String status, BigDecimal total) {}
    public record ListaDePedidos(long total, List<ResumoPedido> primeiros) {}
    public record ProdutoEncontrado(String nome, BigDecimal preco, int estoque, boolean ativo) {}
    public record Saldo(String cliente, BigDecimal credito) {}
    public record Vendas(BigDecimal receita, long totalPedidos, BigDecimal ticketMedio, long aguardandoPagamento) {}

    @Tool(description = "Consulta um pedido pelo número")
    public ResumoPedido consultarPedido(@ToolParam(description = "Número do pedido") long numero) {
        return resumo(pedidos.buscar(numero));
    }

    @Tool(description = "Lista os pedidos mais recentes, com filtros opcionais")
    public ListaDePedidos listarPedidos(
            @ToolParam(required = false, description = "PENDENTE, PAGO, ENVIADO, ENTREGUE ou CANCELADO") String status,
            @ToolParam(required = false, description = "Nome ou parte do nome do cliente") String nomeCliente) {
        var filtro = status == null || status.isBlank() ? null : StatusPedido.valueOf(status.trim().toUpperCase());
        boolean semNome = nomeCliente == null || nomeCliente.isBlank();
        var pagina = pedidos.paginar(filtro, semNome ? clienteSelecionado : null, nomeCliente, 0, LIMITE);
        return new ListaDePedidos(pagina.getTotalElements(),
                pagina.getContent().stream().map(FerramentasDaLoja::resumo).toList());
    }

    @Tool(description = "Busca preço e estoque de produtos pelo nome")
    public List<ProdutoEncontrado> buscarProdutos(@ToolParam(description = "Nome ou parte do nome") String nome) {
        return catalogo.produtos().stream()
                .filter(p -> contem(p.getNome(), nome))
                .limit(LIMITE)
                .map(p -> new ProdutoEncontrado(p.getNome(), p.getPreco(), p.getEstoque(), p.isAtivo()))
                .toList();
    }

    @Tool(description = "Consulta o crédito de clientes. Sem nome, usa o cliente selecionado na tela")
    public List<Saldo> consultarSaldo(@ToolParam(required = false, description = "Nome do cliente") String nome) {
        if (nome == null || nome.isBlank()) {
            if (clienteSelecionado == null) {
                return List.of();
            }
            var c = catalogo.cliente(clienteSelecionado);
            return List.of(new Saldo(c.getNome(), c.getCredito()));
        }
        return catalogo.clientes().stream()
                .filter(c -> contem(c.getNome(), nome))
                .limit(LIMITE)
                .map(c -> new Saldo(c.getNome(), c.getCredito()))
                .toList();
    }

    @Tool(description = "Resumo das vendas: receita confirmada, quantidade de pedidos e ticket médio")
    public Vendas resumoDeVendas() {
        var d = relatorios.dashboard();
        return new Vendas(d.receita(), d.totalPedidos(), d.ticketMedio(), d.aguardandoPagamento());
    }

    @Tool(description = "Produtos ativos com 5 unidades ou menos em estoque")
    public List<ProdutoEncontrado> estoqueBaixo() {
        return relatorios.dashboard().estoqueBaixo().stream()
                .map(p -> new ProdutoEncontrado(p.nome(), p.preco(), p.estoque(), p.ativo()))
                .toList();
    }

    private static boolean contem(String texto, String trecho) {
        return trecho != null && texto.toLowerCase().contains(trecho.trim().toLowerCase());
    }

    private static ResumoPedido resumo(Pedido p) {
        return new ResumoPedido(p.getId(), p.getCliente().getNome(), p.getStatus().getDescricao(), p.getValorTotal());
    }
}
