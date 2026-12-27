package com.itau.order.service;

import com.itau.order.dto.Dtos.*;
import com.itau.order.enums.StatusPedido;
import com.itau.order.model.Pedido;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class RelatorioService {
    private static final Set<StatusPedido> FATURADOS =
            EnumSet.of(StatusPedido.PAGO, StatusPedido.ENVIADO, StatusPedido.ENTREGUE);

    private final PedidoService pedidos;
    private final CatalogoService catalogo;

    public RelatorioService(PedidoService pedidos, CatalogoService catalogo) {
        this.pedidos = pedidos;
        this.catalogo = catalogo;
    }

    public Dashboard dashboard() {
        var todos = pedidos.listar(null, null);
        var faturados = todos.stream().filter(p -> FATURADOS.contains(p.getStatus())).toList();
        var receita = soma(faturados);
        var ticket = faturados.isEmpty() ? BigDecimal.ZERO
                : receita.divide(BigDecimal.valueOf(faturados.size()), 2, RoundingMode.HALF_UP);

        var porStatus = new EnumMap<StatusPedido, Long>(StatusPedido.class);
        for (var s : StatusPedido.values()) {
            porStatus.put(s, todos.stream().filter(p -> p.getStatus() == s).count());
        }

        var dias = new ArrayList<Dia>();
        for (int i = 6; i >= 0; i--) {
            var data = LocalDate.now().minusDays(i);
            var doDia = faturados.stream().filter(p -> p.getDataCriacao().toLocalDate().equals(data)).toList();
            dias.add(new Dia(data.toString(), soma(doDia), doDia.size()));
        }

        var unidades = new HashMap<String, Long>();
        faturados.forEach(p -> p.getItens().forEach(
                i -> unidades.merge(i.getNomeProduto(), (long) i.getQuantidade(), Long::sum)));
        var maisVendidos = unidades.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(5)
                .map(e -> new MaisVendido(e.getKey(), e.getValue()))
                .toList();

        var baixo = catalogo.produtos().stream()
                .filter(p -> p.isAtivo() && p.getEstoque() <= 5)
                .map(ProdutoView::de)
                .toList();

        return new Dashboard(receita, todos.size(), ticket, porStatus.get(StatusPedido.PENDENTE),
                porStatus, dias, maisVendidos, baixo);
    }

    public String csv() {
        var sb = new StringBuilder("id;data;cliente;status;frete;cupom;total\n");
        for (var p : pedidos.listar(null, null)) {
            sb.append(p.getId()).append(';')
              .append(p.getDataCriacao()).append(';')
              .append(celula(p.getCliente().getNome())).append(';')
              .append(p.getStatus()).append(';')
              .append(p.getTipoFrete()).append(';')
              .append(celula(p.getCupom())).append(';')
              .append(p.getValorTotal()).append('\n');
        }
        return sb.toString();
    }

    /** Evita que a planilha interprete texto do usuário como fórmula (CSV injection). */
    static String celula(String texto) {
        if (texto == null) {
            return "";
        }
        var limpo = texto.replace("\"", "\"\"");
        if (!limpo.isEmpty() && "=+-@\t\r".indexOf(limpo.charAt(0)) >= 0) {
            limpo = "'" + limpo;
        }
        return '"' + limpo + '"';
    }

    private static BigDecimal soma(List<Pedido> lista) {
        return lista.stream().map(Pedido::getValorTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
