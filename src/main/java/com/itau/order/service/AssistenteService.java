package com.itau.order.service;

import com.itau.order.dto.Dtos.*;
import com.itau.order.enums.StatusPedido;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Assistente por regras: entende frases digitadas ou ditadas no navegador.
 * Só consulta dados; nada é criado ou cancelado por ele.
 */
@Service
@Transactional(readOnly = true)
public class AssistenteService {
    private static final Pattern NUMERO = Pattern.compile("pedido\\D{0,12}(\\d{1,9})");

    private final PedidoService pedidos;
    private final CatalogoService catalogo;

    public AssistenteService(PedidoService pedidos, CatalogoService catalogo) {
        this.pedidos = pedidos;
        this.catalogo = catalogo;
    }

    public Resposta responder(Pergunta pergunta) {
        if (pergunta == null || pergunta.texto() == null || pergunta.texto().isBlank()
                || pergunta.texto().length() > 300) {
            throw new IllegalArgumentException("Envie um texto de até 300 caracteres");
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
            var baixo = catalogo.produtos().stream()
                    .filter(p -> p.isAtivo() && p.getEstoque() <= 5)
                    .map(p -> p.getNome() + " (" + p.getEstoque() + ")")
                    .collect(Collectors.joining(", "));
            return new Resposta("ESTOQUE_BAIXO",
                    baixo.isEmpty() ? "Nenhum produto com estoque baixo." : "Estoque baixo: " + baixo + ".");
        }
        if (texto.contains("pedidos")) {
            var status = texto.contains("pendente") ? StatusPedido.PENDENTE : null;
            var lista = pedidos.listar(status, pergunta.clienteId());
            var resumo = lista.stream().limit(5)
                    .map(p -> "#" + p.getId() + " " + p.getStatus().getDescricao())
                    .collect(Collectors.joining("; "));
            return new Resposta("LISTAR_PEDIDOS", lista.isEmpty() ? "Nenhum pedido encontrado."
                    : lista.size() + " pedido(s). Mais recentes: " + resumo + ".");
        }
        return new Resposta("AJUDA",
                "Tente: \"status do pedido 3\", \"qual o saldo?\", \"pedidos pendentes\" ou \"estoque baixo\".");
    }
}
