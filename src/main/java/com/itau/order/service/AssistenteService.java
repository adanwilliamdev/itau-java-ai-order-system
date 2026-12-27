package com.itau.order.service;

import com.itau.order.dto.Dtos.*;
import com.itau.order.enums.StatusPedido;
import com.itau.order.ia.AssistenteIA;
import com.itau.order.repository.ProdutoRepository;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Responde com o modelo de IA quando ele está ligado; senão, por regras.
 * Só consulta dados. Sem transação aqui, para não prender uma conexão enquanto o modelo gera.
 */
@Service
public class AssistenteService {
    private static final Pattern NUMERO = Pattern.compile("pedido\\D{0,12}(\\d{1,9})");

    private final PedidoService pedidos;
    private final CatalogoService catalogo;

    private final ProdutoRepository produtos;

    private final AssistenteIA ia;

    public AssistenteService(PedidoService pedidos, CatalogoService catalogo, ProdutoRepository produtos,
                             AssistenteIA ia) {
        this.ia = ia;
        this.produtos = produtos;
        this.pedidos = pedidos;
        this.catalogo = catalogo;
    }

    public Resposta responder(Pergunta pergunta) {
        if (pergunta == null || pergunta.texto() == null || pergunta.texto().isBlank()
                || pergunta.texto().length() > 300) {
            throw new IllegalArgumentException("Envie um texto de até 300 caracteres");
        }
        var daIa = ia.responder(pergunta.texto(), pergunta.clienteId());
        if (daIa.isPresent()) {
            return new Resposta("IA", daIa.get());
        }
        var texto = Normalizer.normalize(pergunta.texto().toLowerCase(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");

        var numero = NUMERO.matcher(texto);
        if (numero.find()) {
            var p = pedidos.buscar(Long.parseLong(numero.group(1)));
            return new Resposta("STATUS_PEDIDO", "Pedido #" + p.getId() + " de " + p.getCliente().getNome()
                    + ": " + p.getStatus().getDescricao() + ". Total R$ " + p.getValorTotal() + ".");
        }
        if (texto.contains("saldo") || texto.contains("credito")) {
            if (pergunta.clienteId() == null) {
                return new Resposta("SALDO", "Escolha um cliente para consultar o saldo.");
            }
            var c = catalogo.cliente(pergunta.clienteId());
            return new Resposta("SALDO", c.getNome() + " tem R$ " + c.getCredito() + " de crédito.");
        }
        if (texto.contains("estoque")) {
            var baixo = produtos.findByAtivoTrueAndEstoqueLessThanEqualOrderById(5).stream()
                    .map(p -> p.getNome() + " (" + p.getEstoque() + ")")
                    .collect(Collectors.joining(", "));
            return new Resposta("ESTOQUE_BAIXO",
                    baixo.isEmpty() ? "Nenhum produto com estoque baixo." : "Estoque baixo: " + baixo + ".");
        }
        if (texto.contains("pedidos")) {
            var status = texto.contains("pendente") ? StatusPedido.PENDENTE : null;
            var recentes = pedidos.paginar(status, pergunta.clienteId(), null, 0, 5);
            var resumo = recentes.getContent().stream()
                    .map(p -> "#" + p.getId() + " " + p.getStatus().getDescricao())
                    .collect(Collectors.joining("; "));
            return new Resposta("LISTAR_PEDIDOS", recentes.isEmpty() ? "Nenhum pedido encontrado."
                    : recentes.getTotalElements() + " pedido(s). Mais recentes: " + resumo + ".");
        }
        return new Resposta("AJUDA",
                "Tente: \"status do pedido 3\", \"qual o saldo?\", \"pedidos pendentes\" ou \"estoque baixo\".");
    }
}
