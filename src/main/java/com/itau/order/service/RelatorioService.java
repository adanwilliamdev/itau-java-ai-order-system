package com.itau.order.service;

import com.itau.order.dto.Dtos.*;
import com.itau.order.enums.StatusPedido;
import com.itau.order.repository.PedidoRepository;
import com.itau.order.repository.ProdutoRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.PrintWriter;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class RelatorioService {
    private static final Set<StatusPedido> FATURADOS =
            EnumSet.of(StatusPedido.PAGO, StatusPedido.ENVIADO, StatusPedido.ENTREGUE);

    private final PedidoRepository pedidos;
    private final ProdutoRepository produtos;

    private final ZoneId zona;

    public RelatorioService(PedidoRepository pedidos, ProdutoRepository produtos,
                            @Value("${app.zona:America/Sao_Paulo}") ZoneId zona) {
        this.zona = zona;
        this.pedidos = pedidos;
        this.produtos = produtos;
    }

    public Dashboard dashboard() {
        var porStatus = new EnumMap<StatusPedido, Long>(StatusPedido.class);
        for (var s : StatusPedido.values()) {
            porStatus.put(s, 0L);
        }
        long total = 0;
        long faturados = 0;
        var receita = BigDecimal.ZERO;
        for (var linha : pedidos.totaisPorStatus()) {
            var status = (StatusPedido) linha[0];
            long quantidade = (Long) linha[1];
            porStatus.put(status, quantidade);
            total += quantidade;
            if (FATURADOS.contains(status)) {
                faturados += quantidade;
                receita = receita.add((BigDecimal) linha[2]);
            }
        }
        var ticket = faturados == 0 ? BigDecimal.ZERO
                : receita.divide(BigDecimal.valueOf(faturados), 2, RoundingMode.HALF_UP);

        var inicio = LocalDate.now(zona).minusDays(6);
        var porDia = new HashMap<LocalDate, Dia>();
        for (var linha : pedidos.vendasDesde(FATURADOS, inicio.atStartOfDay(zona).toInstant())) {
            var data = LocalDate.ofInstant((Instant) linha[0], zona);
            var anterior = porDia.getOrDefault(data, new Dia(data.toString(), BigDecimal.ZERO, 0));
            porDia.put(data, new Dia(anterior.data(), anterior.receita().add((BigDecimal) linha[1]),
                    anterior.pedidos() + 1));
        }
        var dias = inicio.datesUntil(inicio.plusDays(7))
                .map(d -> porDia.getOrDefault(d, new Dia(d.toString(), BigDecimal.ZERO, 0)))
                .toList();

        var maisVendidos = pedidos.maisVendidos(FATURADOS, PageRequest.of(0, 5)).stream()
                .map(l -> new MaisVendido((String) l[0], ((Number) l[1]).longValue()))
                .toList();

        var baixo = produtos.findByAtivoTrueAndEstoqueLessThanEqualOrderById(5).stream()
                .map(ProdutoView::de)
                .toList();

        return new Dashboard(receita, total, ticket, porStatus.get(StatusPedido.PENDENTE),
                porStatus, dias, maisVendidos, baixo);
    }

    /** Escreve linha a linha, sem montar o arquivo inteiro na memória. */
    public void csv(PrintWriter saida) {
        saida.write("\uFEFFid;data;cliente;status;frete;cupom;total\n");
        var formato = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(zona);
        try (var linhas = pedidos.linhasDoCsv()) {
            linhas.forEach(l -> saida.write(l[0] + ";" + formato.format((Instant) l[1]) + ";" + celula((String) l[2]) + ";" + l[3] + ";"
                    + l[4] + ";" + celula((String) l[5]) + ";" + decimal((BigDecimal) l[6]) + "\n"));
        }
    }

    /** Vírgula decimal, como o Excel em português espera. */
    private static String decimal(BigDecimal valor) {
        return valor.toPlainString().replace('.', ',');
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
}
