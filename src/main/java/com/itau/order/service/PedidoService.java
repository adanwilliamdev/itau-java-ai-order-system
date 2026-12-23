package com.itau.order.service;

import com.itau.order.chain.ValidadorPedido;
import com.itau.order.model.Pedido;
import com.itau.order.observer.ObservadorPedido;
import com.itau.order.strategy.CalculoFreteStrategy;
import com.itau.order.state.PendenteState;
import com.itau.order.enums.TipoFrete;
import com.itau.order.enums.StatusPedido;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class PedidoService {
    private List<Pedido> pedidos = new ArrayList<>();
    private List<ObservadorPedido> observadores = new ArrayList<>();
    private Long nextId = 1L;

    @Autowired
    private List<CalculoFreteStrategy> estrategiasFrete;

    @Autowired
    private ValidadorPedido validadorChain;

    @Autowired
    private EstoqueService estoqueService;

    @Autowired
    private PagamentoService pagamentoService;

    public synchronized Pedido criarPedido(Pedido pedido) {
        if (pedido.getCliente() == null || pedido.getCliente().getId() == null
                || pedido.getTipoFrete() == null
                || pedido.getItens() == null || pedido.getItens().isEmpty()) {
            throw new IllegalArgumentException("Informe cliente.id, tipoFrete e ao menos um item");
        }
        // Nome e preço vêm do catálogo; itens repetidos são somados
        var quantidades = new java.util.LinkedHashMap<Long, Integer>();
        for (var item : pedido.getItens()) {
            if (item == null || item.getQuantidade() == null
                    || item.getQuantidade() <= 0 || item.getQuantidade() > 1000) {
                throw new IllegalArgumentException("Quantidade deve estar entre 1 e 1000");
            }
            var produto = estoqueService.buscarProduto(item.getProdutoId());
            item.setNomeProduto(produto.nome());
            item.setPrecoUnitario(produto.preco());
            quantidades.merge(item.getProdutoId(), item.getQuantidade(), Integer::sum);
        }
        quantidades.forEach((id, qtd) -> {
            if (!estoqueService.verificarDisponibilidade(id, qtd)) {
                throw new IllegalArgumentException("Estoque insuficiente para produto " + id);
            }
        });
        pedido.setId(nextId);
        pedido.setDataCriacao(LocalDateTime.now());
        pedido.setDataAtualizacao(LocalDateTime.now());
        
        double totalItens = pedido.getItens().stream()
            .mapToDouble(item -> item.getSubtotal())
            .sum();
        pedido.setValorTotal(totalItens);
        
        CalculoFreteStrategy estrategia = encontrarEstrategia(pedido.getTipoFrete());
        double valorFrete = estrategia.calcular(pedido);
        pedido.setValorFrete(valorFrete);
        pedido.setValorTotal(totalItens + valorFrete);
        
        System.out.println("\n🔍 INICIANDO VALIDAÇÕES...");
        try {
            validadorChain.validar(pedido);
        } catch (Exception e) {
            throw new IllegalArgumentException(e.getMessage());
        }
        System.out.println("✅ TODAS AS VALIDAÇÕES PASSARAM!\n");
        
        quantidades.forEach(estoqueService::baixarEstoque);
        pagamentoService.processarPagamento(pedido.getCliente().getId(), 
                                          pedido.getValorTotal());
        
        pedido.setEstado(new PendenteState());
        pedidos.add(pedido);
        nextId++;
        
        notificarObservadores(pedido, "Pedido criado com sucesso!");
        
        System.out.println("✅ PEDIDO #" + pedido.getId() + " CRIADO COM SUCESSO!");
        System.out.println("   Total: R$ " + String.format("%.2f", pedido.getValorTotal()));
        System.out.println("   Status: " + pedido.getStatus().getDescricao() + "\n");
        
        return pedido;
    }

    public synchronized void atualizarEstadoPedido(Long pedidoId) {
        Pedido pedido = buscarPedido(pedidoId);
        if (pedido == null) {
            throw new java.util.NoSuchElementException("Pedido não encontrado");
        }
        
        System.out.println("\n🔄 ATUALIZANDO ESTADO DO PEDIDO #" + pedidoId);
        StatusPedido statusAnterior = pedido.getStatus();
        pedido.proximoEstado();
        
        String evento = "Status atualizado: " + statusAnterior.getDescricao() + 
                       " → " + pedido.getStatus().getDescricao();
        notificarObservadores(pedido, evento);
        
        System.out.println("✅ Estado atualizado com sucesso!\n");
    }

    public synchronized void cancelarPedido(Long pedidoId) {
        Pedido pedido = buscarPedido(pedidoId);
        if (pedido == null) {
            throw new java.util.NoSuchElementException("Pedido não encontrado");
        }
        
        System.out.println("\n❌ CANCELANDO PEDIDO #" + pedidoId);
        pedido.cancelar(); // lança exceção se o estado não permitir
        pedido.getItens().forEach(i ->
            estoqueService.devolverEstoque(i.getProdutoId(), i.getQuantidade()));
        pagamentoService.estornar(pedido.getCliente().getId(), pedido.getValorTotal());
        
        String evento = "Pedido cancelado - " + pedido.getObservacoes();
        notificarObservadores(pedido, evento);
        
        System.out.println("✅ Pedido cancelado com sucesso!\n");
    }

    private CalculoFreteStrategy encontrarEstrategia(TipoFrete tipo) {
        return estrategiasFrete.stream()
            .filter(e -> {
                switch(tipo) {
                    case EXPRESSO: return e instanceof com.itau.order.strategy.FreteExpressoStrategy;
                    case ECONOMICO: return e instanceof com.itau.order.strategy.FreteEconomicoStrategy;
                    case RETIRADA_LOJA: return e instanceof com.itau.order.strategy.RetiradaLojaStrategy;
                    default: return false;
                }
            })
            .findFirst()
            .orElseThrow(() -> new RuntimeException("Estratégia de frete não encontrada"));
    }

    public void adicionarObservador(ObservadorPedido observador) {
        observadores.add(observador);
    }

    private void notificarObservadores(Pedido pedido, String evento) {
        System.out.println("\n📢 NOTIFICANDO OBSERVADORES...");
        observadores.stream()
            .filter(obs -> pedido.getCliente().getPreferenciasNotificacao() != null)
            .filter(obs -> pedido.getCliente().getPreferenciasNotificacao().contains(obs.getTipo()))
            .forEach(obs -> obs.notificar(pedido, evento));
    }

    public Pedido buscarPedido(Long id) {
        return pedidos.stream()
            .filter(p -> p.getId().equals(id))
            .findFirst()
            .orElse(null);
    }

    public List<Pedido> listarPedidos() {
        return pedidos;
    }
}