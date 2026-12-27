package com.itau.order.dto;

import com.itau.order.enums.Papel;
import com.itau.order.enums.StatusPedido;
import com.itau.order.enums.TipoCupom;
import com.itau.order.enums.TipoFrete;
import com.itau.order.model.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Contratos da API: as entidades JPA nunca são expostas diretamente. */
public final class Dtos {
    private Dtos() {}

    public record ClienteRef(@NotNull Long id) {}
    public record NovoItem(@NotNull Long produtoId,
                           @NotNull @Min(1) @Max(1000) Integer quantidade) {}
    public record NovoPedido(@NotNull @Valid ClienteRef cliente, @NotNull TipoFrete tipoFrete,
                             @NotEmpty List<@NotNull @Valid NovoItem> itens,
                             String cupom, @Size(max = 500) String observacoes) {}

    public record Orcamento(BigDecimal subtotal, BigDecimal desconto, BigDecimal valorFrete,
                            BigDecimal valorTotal, String prazo) {}

    public record ItemView(Long produtoId, String nomeProduto, Integer quantidade,
                           BigDecimal precoUnitario, BigDecimal subtotal) {}

    public record PedidoView(Long id, Long clienteId, String clienteNome, StatusPedido status,
                             String statusDescricao, TipoFrete tipoFrete, List<ItemView> itens,
                             BigDecimal subtotal, BigDecimal desconto, BigDecimal valorFrete,
                             BigDecimal valorTotal, String cupom, String observacoes,
                             Instant dataCriacao, Instant dataAtualizacao) {
        public static PedidoView de(Pedido p) {
            var itens = p.getItens().stream()
                    .map(i -> new ItemView(i.getProdutoId(), i.getNomeProduto(), i.getQuantidade(),
                            i.getPrecoUnitario(), i.getSubtotal()))
                    .toList();
            return new PedidoView(p.getId(), p.getCliente().getId(), p.getCliente().getNome(),
                    p.getStatus(), p.getStatus().getDescricao(), p.getTipoFrete(), itens,
                    p.getSubtotal(), p.getDesconto(), p.getValorFrete(), p.getValorTotal(),
                    p.getCupom(), p.getObservacoes(), p.getDataCriacao(), p.getDataAtualizacao());
        }
    }

    public record EventoView(Long pedidoId, StatusPedido status, String canal, String destino,
                             String mensagem, Instant quando) {
        public static EventoView de(Evento e) {
            return new EventoView(e.getPedidoId(), e.getStatus(), e.getCanal(), e.getDestino(),
                    e.getMensagem(), e.getQuando());
        }
    }

    public record ProdutoForm(@NotBlank @Size(max = 120) String nome, String categoria,
                              @NotNull @Positive BigDecimal preco,
                              @NotNull @Min(0) @Max(1_000_000) Integer estoque,
                              Boolean ativo, Long versao) {}
    public record Reposicao(@NotNull @Min(1) @Max(10_000) Integer quantidade) {}
    public record ProdutoView(Long id, String nome, String categoria, BigDecimal preco,
                              int estoque, boolean ativo, Long versao) {
        public static ProdutoView de(Produto p) {
            return new ProdutoView(p.getId(), p.getNome(), p.getCategoria(), p.getPreco(),
                    p.getEstoque(), p.isAtivo(), p.getVersao());
        }
    }

    public record ClienteForm(@NotBlank @Size(max = 120) String nome, @NotBlank @Email String email,
                              String telefone, @PositiveOrZero BigDecimal credito,
                              List<String> preferenciasNotificacao) {}
    public record Recarga(@NotNull @Positive BigDecimal valor) {}
    public record ClienteView(Long id, String nome, String email, String telefone,
                              BigDecimal credito, Set<String> preferenciasNotificacao) {
        public static ClienteView de(Cliente c) {
            return new ClienteView(c.getId(), c.getNome(), c.getEmail(), c.getTelefone(),
                    c.getCredito(), c.getPreferenciasNotificacao());
        }
    }

    public record CupomForm(@NotBlank String codigo, @NotNull TipoCupom tipo, BigDecimal valor) {}
    public record CupomView(String codigo, TipoCupom tipo, BigDecimal valor, boolean ativo) {
        public static CupomView de(Cupom c) {
            return new CupomView(c.getCodigo(), c.getTipo(), c.getValor(), c.isAtivo());
        }
    }

    public record Dia(String data, BigDecimal receita, long pedidos) {}
    public record MaisVendido(String nome, long unidades) {}
    public record Dashboard(BigDecimal receita, long totalPedidos, BigDecimal ticketMedio,
                            long aguardandoPagamento, Map<StatusPedido, Long> porStatus,
                            List<Dia> ultimosDias, List<MaisVendido> maisVendidos,
                            List<ProdutoView> estoqueBaixo) {}

    public record Pagina<T>(List<T> itens, int pagina, int tamanho, long total, int totalPaginas) {}

    public record Login(String login, String senha) {}
    public record Sessao(String token, String login, Papel papel, long expiraEmSegundos) {}
    public record UsuarioForm(@NotBlank String login, @NotBlank String senha, @NotNull Papel papel) {}
    public record TrocaSenha(String senhaAtual, String novaSenha) {}
    public record Situacao(@NotNull Boolean ativo) {}
    public record NovaSenha(@NotBlank String novaSenha) {}
    public record AuditoriaView(Instant quando, String quem, String acao, String alvo) {
        public static AuditoriaView de(Auditoria a) {
            return new AuditoriaView(a.getQuando(), a.getQuem(), a.getAcao(), a.getAlvo());
        }
    }
    public record UsuarioView(Long id, String login, Papel papel, boolean ativo) {
        public static UsuarioView de(Usuario u) {
            return new UsuarioView(u.getId(), u.getLogin(), u.getPapel(), u.isAtivo());
        }
    }

    public record Pergunta(@NotBlank @Size(max = 300) String texto, Long clienteId) {}
    public record Resposta(String intencao, String mensagem) {}
}
