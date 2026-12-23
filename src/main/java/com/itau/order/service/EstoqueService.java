package com.itau.order.service;

import org.springframework.stereotype.Service;
import java.util.HashMap;
import java.util.Map;

@Service
public class EstoqueService {
    private Map<Long, Integer> estoque = new HashMap<>();

    public record Produto(String nome, double preco) {}

    private final Map<Long, Produto> catalogo = Map.of(
        1L, new Produto("Notebook Dell", 4500.0),
        2L, new Produto("Mouse Logitech", 150.0),
        3L, new Produto("Teclado", 300.0),
        4L, new Produto("Monitor", 1200.0));

    public Produto buscarProduto(Long id) {
        Produto p = id == null ? null : catalogo.get(id);
        if (p == null) throw new IllegalArgumentException("Produto inexistente: " + id);
        return p;
    }

    public void devolverEstoque(Long produtoId, Integer quantidade) {
        estoque.merge(produtoId, quantidade, Integer::sum);
    }

    public EstoqueService() {
        estoque.put(1L, 100);
        estoque.put(2L, 50);
        estoque.put(3L, 25);
        estoque.put(4L, 0);
    }

    public boolean verificarDisponibilidade(Long produtoId, Integer quantidade) {
        return estoque.getOrDefault(produtoId, 0) >= quantidade;
    }

    public void baixarEstoque(Long produtoId, Integer quantidade) {
        if (verificarDisponibilidade(produtoId, quantidade)) {
            estoque.put(produtoId, estoque.get(produtoId) - quantidade);
            System.out.println("📦 Baixa de estoque: Produto " + produtoId + 
                             " | Quantidade: " + quantidade);
        } else {
            throw new RuntimeException("Estoque insuficiente para produto " + produtoId);
        }
    }
}