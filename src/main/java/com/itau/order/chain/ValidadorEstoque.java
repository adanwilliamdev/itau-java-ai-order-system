package com.itau.order.chain;

import com.itau.order.repository.ProdutoRepository;
import com.itau.order.model.Pedido;
import org.springframework.stereotype.Component;

@Component
public class ValidadorEstoque extends ValidadorPedido {
    private final ProdutoRepository produtos;

    public ValidadorEstoque(ProdutoRepository produtos) {
        this.produtos = produtos;
    }

    @Override
    protected void processar(Pedido pedido) {
        for (var item : pedido.getItens()) {
            var produto = produtos.findById(item.getProdutoId()).orElseThrow();
            if (produto.getEstoque() < item.getQuantidade()) {
                throw new IllegalArgumentException("Estoque insuficiente de " + produto.getNome()
                        + " (disponível: " + produto.getEstoque() + ")");
            }
        }
    }
}
