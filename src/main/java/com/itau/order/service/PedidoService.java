package com.itau.order.service;

import com.itau.order.chain.ValidadorPedido;
import com.itau.order.dto.Dtos.*;
import com.itau.order.enums.StatusPedido;
import com.itau.order.enums.TipoCupom;
import com.itau.order.model.*;
import com.itau.order.observer.ObservadorPedido;
import com.itau.order.repository.*;
import com.itau.order.strategy.CalculoFreteStrategy;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.NoSuchElementException;

@Service
@Transactional
public class PedidoService {
    private final PedidoRepository pedidos;
    private final ProdutoRepository produtos;
    private final ClienteRepository clientes;
    private final CupomRepository cupons;
    private final EventoRepository eventos;
    private final List<CalculoFreteStrategy> estrategias;
    private final List<ObservadorPedido> observadores;
    private final ValidadorPedido validador;

    public PedidoService(PedidoRepository pedidos, ProdutoRepository produtos, ClienteRepository clientes,
                         CupomRepository cupons, EventoRepository eventos,
                         List<CalculoFreteStrategy> estrategias, List<ObservadorPedido> observadores,
                         ValidadorPedido validador) {
        this.pedidos = pedidos;
        this.produtos = produtos;
        this.clientes = clientes;
        this.cupons = cupons;
        this.eventos = eventos;
        this.estrategias = estrategias;
        this.observadores = observadores;
        this.validador = validador;
    }

    /** Calcula o preço sem gravar nada. */
    @Transactional(readOnly = true)
    public Orcamento simular(NovoPedido novo) {
        Pedido p = montar(novo);
        return new Orcamento(p.getSubtotal(), p.getDesconto(), p.getValorFrete(), p.getValorTotal(),
                estrategia(p).getDescricao());
    }

    /** Cria o pedido e reserva o estoque. O crédito só é debitado no pagamento. */
    public Pedido criar(NovoPedido novo) {
        Pedido pedido = montar(novo);
        validador.validar(pedido);
        for (var item : pedido.getItens()) {
            var produto = produtos.findById(item.getProdutoId()).orElseThrow();
            produto.setEstoque(produto.getEstoque() - item.getQuantidade());
            produtos.save(produto);
        }
        pedido.setDataCriacao(LocalDateTime.now());
        pedido.setDataAtualizacao(LocalDateTime.now());
        pedido = pedidos.save(pedido);
        registrar(pedido, "Pedido criado");
        return pedido;
    }

    public Pedido avancar(Long id) {
        Pedido pedido = buscar(id);
        StatusPedido anterior = pedido.getStatus();
        if (anterior == StatusPedido.PENDENTE) {
            debitar(pedido); // se faltar crédito, o status não muda
        }
        pedido.proximoEstado();
        pedidos.save(pedido);
        registrar(pedido, anterior.getDescricao() + " → " + pedido.getStatus().getDescricao());
        return pedido;
    }

    public Pedido cancelar(Long id) {
        Pedido pedido = buscar(id);
        StatusPedido anterior = pedido.getStatus();
        pedido.cancelar();
        for (var item : pedido.getItens()) {
            produtos.findById(item.getProdutoId()).ifPresent(produto -> {
                produto.setEstoque(produto.getEstoque() + item.getQuantidade());
                produtos.save(produto);
            });
        }
        boolean estorno = anterior == StatusPedido.PAGO;
        if (estorno) {
            var cliente = pedido.getCliente();
            cliente.setCredito(cliente.getCredito().add(pedido.getValorTotal()));
            pedido.setCliente(clientes.save(cliente));
        }
        pedidos.save(pedido);
        registrar(pedido, estorno ? "Pedido cancelado e valor estornado" : "Pedido cancelado");
        return pedido;
    }

    @Transactional(readOnly = true)
    public Pedido buscar(Long id) {
        return pedidos.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Pedido não encontrado: " + id));
    }

    @Transactional(readOnly = true)
    public List<Pedido> listar(StatusPedido status, Long clienteId) {
        return pedidos.findAllByOrderByIdDesc().stream()
                .filter(p -> status == null || p.getStatus() == status)
                .filter(p -> clienteId == null || p.getCliente().getId().equals(clienteId))
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<Pedido> paginar(StatusPedido status, Long clienteId, String busca, int pagina, int tamanho) {
        if (pagina < 0 || tamanho < 1 || tamanho > 100) {
            throw new IllegalArgumentException("pagina começa em 0 e tamanho vai de 1 a 100");
        }
        var texto = busca == null ? "" : busca.trim().toLowerCase().replace("\\", "");
        var digitos = texto.replaceFirst("^#", "");
        Long numero = digitos.matches("\\d{1,18}") ? Long.parseLong(digitos) : -1L;
        return pedidos.buscar(
                status == null ? EnumSet.allOf(StatusPedido.class) : EnumSet.of(status),
                clienteId == null ? 0L : clienteId, clienteId == null ? Long.MAX_VALUE : clienteId,
                "%" + texto + "%", numero,
                PageRequest.of(pagina, tamanho, Sort.by(Sort.Direction.DESC, "id")));
    }

    @Transactional(readOnly = true)
    public List<Evento> historico(Long id) {
        buscar(id);
        return eventos.findByPedidoIdOrderByIdAsc(id);
    }

    private Pedido montar(NovoPedido novo) {
        if (novo == null || novo.cliente() == null || novo.cliente().id() == null
                || novo.tipoFrete() == null || novo.itens() == null || novo.itens().isEmpty()) {
            throw new IllegalArgumentException("Informe cliente.id, tipoFrete e ao menos um item");
        }
        if (novo.observacoes() != null && novo.observacoes().length() > 500) {
            throw new IllegalArgumentException("Observações: máximo de 500 caracteres");
        }
        Pedido pedido = new Pedido();
        pedido.setCliente(clientes.findById(novo.cliente().id())
                .orElseThrow(() -> new NoSuchElementException("Cliente não encontrado")));
        pedido.setTipoFrete(novo.tipoFrete());
        pedido.setObservacoes(novo.observacoes());

        // Itens repetidos são somados; nome e preço vêm sempre do catálogo
        var quantidades = new LinkedHashMap<Long, Integer>();
        for (var item : novo.itens()) {
            if (item == null || item.produtoId() == null || item.quantidade() == null
                    || item.quantidade() <= 0 || item.quantidade() > 1000) {
                throw new IllegalArgumentException("Cada item precisa de produtoId e quantidade entre 1 e 1000");
            }
            quantidades.merge(item.produtoId(), item.quantidade(), Integer::sum);
        }
        quantidades.forEach((produtoId, quantidade) -> {
            var produto = produtos.findById(produtoId).filter(Produto::isAtivo)
                    .orElseThrow(() -> new IllegalArgumentException("Produto indisponível: " + produtoId));
            var item = new ItemPedido();
            item.setProdutoId(produtoId);
            item.setNomeProduto(produto.getNome());
            item.setPrecoUnitario(produto.getPreco());
            item.setQuantidade(quantidade);
            pedido.adicionarItem(item);
        });

        pedido.setSubtotal(pedido.getItens().stream().map(ItemPedido::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        pedido.setValorFrete(estrategia(pedido).calcular(pedido));
        pedido.setDesconto(BigDecimal.ZERO);
        aplicarCupom(pedido, novo.cupom());
        pedido.setValorTotal(pedido.getSubtotal().subtract(pedido.getDesconto()).add(pedido.getValorFrete()));
        return pedido;
    }

    private void aplicarCupom(Pedido pedido, String codigo) {
        if (codigo == null || codigo.isBlank()) {
            return;
        }
        var cupom = cupons.findByCodigoIgnoreCase(codigo.trim()).filter(Cupom::isAtivo)
                .orElseThrow(() -> new IllegalArgumentException("Cupom inválido: " + codigo.trim()));
        pedido.setCupom(cupom.getCodigo());
        if (cupom.getTipo() == TipoCupom.FRETE_GRATIS) {
            pedido.setValorFrete(BigDecimal.ZERO.setScale(2));
        } else if (cupom.getTipo() == TipoCupom.PERCENTUAL) {
            pedido.setDesconto(pedido.getSubtotal().multiply(cupom.getValor())
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP));
        } else {
            pedido.setDesconto(cupom.getValor().min(pedido.getSubtotal()));
        }
    }

    private void debitar(Pedido pedido) {
        var cliente = pedido.getCliente();
        if (cliente.getCredito().compareTo(pedido.getValorTotal()) < 0) {
            throw new IllegalStateException("Crédito insuficiente para pagar o pedido");
        }
        cliente.setCredito(cliente.getCredito().subtract(pedido.getValorTotal()));
        pedido.setCliente(clientes.save(cliente));
    }

    private CalculoFreteStrategy estrategia(Pedido pedido) {
        return estrategias.stream()
                .filter(e -> e.getTipo() == pedido.getTipoFrete())
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Estratégia de frete não encontrada"));
    }

    /** Grava a linha do histórico e uma notificação (simulada) por canal que o cliente aceita. */
    private void registrar(Pedido pedido, String mensagem) {
        eventos.save(evento(pedido, mensagem, null, null));
        var cliente = pedido.getCliente();
        observadores.stream()
                .filter(o -> cliente.getPreferenciasNotificacao().contains(o.getTipo()))
                .forEach(o -> eventos.save(evento(pedido, mensagem, o.getTipo(), o.destino(cliente))));
    }

    private Evento evento(Pedido pedido, String mensagem, String canal, String destino) {
        var e = new Evento();
        e.setPedidoId(pedido.getId());
        e.setStatus(pedido.getStatus());
        e.setMensagem(mensagem);
        e.setCanal(canal);
        e.setDestino(destino);
        e.setQuando(LocalDateTime.now());
        return e;
    }
}
