package com.itau.order.service;

import com.itau.order.exception.ConflitoException;
import com.itau.order.exception.NaoEncontradoException;
import com.itau.order.dto.Dtos.*;
import com.itau.order.enums.TipoCupom;
import com.itau.order.model.*;
import com.itau.order.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Cadastros: produtos, clientes e cupons. */
@Service
@Transactional
public class CatalogoService {
    private static final Set<String> CANAIS = Set.of("EMAIL", "SMS", "PUSH");
    private static final BigDecimal MAXIMO = new BigDecimal("1000000");

    private final ProdutoRepository produtos;
    private final ClienteRepository clientes;
    private final CupomRepository cupons;

    private final AuditoriaService auditoria;

    public CatalogoService(ProdutoRepository produtos, ClienteRepository clientes, CupomRepository cupons,
                           AuditoriaService auditoria) {
        this.auditoria = auditoria;
        this.produtos = produtos;
        this.clientes = clientes;
        this.cupons = cupons;
    }

    @Transactional(readOnly = true)
    public List<Produto> produtos() {
        return produtos.findAll();
    }

    public Produto salvarProduto(Long id, ProdutoForm form) {
        exigir(form != null && preenchido(form.nome()), "Informe o nome do produto");
        exigir(valido(form.preco()) && form.preco().signum() > 0, "Preço deve ser maior que zero");
        exigir(form.estoque() != null && form.estoque() >= 0 && form.estoque() <= 1_000_000,
                "Estoque deve estar entre 0 e 1.000.000");
        var produto = id == null ? new Produto() : produto(id);
        // Recusa a edição feita sobre uma versão antiga (ex.: houve venda com o formulário aberto)
        if (id != null && !Objects.equals(form.versao(), produto.getVersao())) {
            throw new ConflitoException("O produto mudou enquanto você editava. Atualize e tente de novo.");
        }
        produto.setNome(form.nome().trim());
        produto.setCategoria(preenchido(form.categoria()) ? form.categoria().trim() : "Geral");
        produto.setPreco(form.preco().setScale(2, RoundingMode.HALF_UP));
        produto.setEstoque(form.estoque());
        produto.setAtivo(form.ativo() == null || form.ativo());
        return produtos.save(produto);
    }

    public Produto repor(Long id, Integer quantidade) {
        exigir(quantidade != null && quantidade > 0 && quantidade <= 10_000,
                "Reposição deve estar entre 1 e 10.000");
        var produto = produto(id);
        produto.setEstoque(produto.getEstoque() + quantidade);
        return produtos.save(produto);
    }

    @Transactional(readOnly = true)
    public List<Cliente> clientes() {
        return clientes.findAll();
    }

    public Cliente salvarCliente(Long id, ClienteForm form) {
        exigir(form != null && preenchido(form.nome()), "Informe o nome do cliente");
        exigir(form.email() != null && form.email().matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"), "E-mail inválido");
        var cliente = id == null ? new Cliente() : cliente(id);
        cliente.setNome(form.nome().trim());
        cliente.setEmail(form.email().trim());
        cliente.setTelefone(form.telefone());
        // Crédito inicial só no cadastro; depois, apenas por recarga
        if (id == null && form.credito() != null) {
            exigir(valido(form.credito()) && form.credito().signum() >= 0, "Crédito inválido");
            cliente.setCredito(form.credito().setScale(2, RoundingMode.HALF_UP));
        }
        var canais = new LinkedHashSet<String>();
        if (form.preferenciasNotificacao() != null) {
            exigir(form.preferenciasNotificacao().stream().allMatch(c -> c != null && CANAIS.contains(c)),
                    "Canais válidos: EMAIL, SMS, PUSH");
            canais.addAll(form.preferenciasNotificacao());
        }
        cliente.setPreferenciasNotificacao(canais);
        var salvo = clientes.save(cliente);
        if (id == null && salvo.getCredito().signum() > 0) {
            auditoria.registrar("Crédito inicial", salvo.getNome() + ": R$ " + salvo.getCredito());
        }
        return salvo;
    }

    public Cliente recarregar(Long id, BigDecimal valor) {
        exigir(valido(valor) && valor.signum() > 0, "Valor da recarga deve ser maior que zero");
        var cliente = cliente(id);
        var recarga = valor.setScale(2, RoundingMode.HALF_UP);
        cliente.setCredito(cliente.getCredito().add(recarga));
        auditoria.registrar("Crédito adicionado", cliente.getNome() + ": R$ " + recarga);
        return clientes.save(cliente);
    }

    @Transactional(readOnly = true)
    public List<Cupom> cupons() {
        return cupons.findAll();
    }

    public Cupom criarCupom(CupomForm form) {
        exigir(form != null && form.codigo() != null && form.codigo().trim().matches("[A-Za-z0-9]{3,20}"),
                "Código: de 3 a 20 letras ou números");
        exigir(form.tipo() != null, "Informe o tipo do cupom");
        var codigo = form.codigo().trim().toUpperCase();
        exigir(cupons.findByCodigoIgnoreCase(codigo).isEmpty(), "Já existe um cupom com esse código");
        var valor = form.tipo() == TipoCupom.FRETE_GRATIS ? BigDecimal.ZERO : form.valor();
        if (form.tipo() != TipoCupom.FRETE_GRATIS) {
            exigir(valido(valor) && valor.signum() > 0, "Informe o valor do desconto");
            exigir(form.tipo() != TipoCupom.PERCENTUAL || valor.compareTo(BigDecimal.valueOf(90)) <= 0,
                    "Percentual máximo: 90");
        }
        var cupom = new Cupom();
        cupom.setCodigo(codigo);
        cupom.setTipo(form.tipo());
        cupom.setValor(valor);
        return cupons.save(cupom);
    }

    public Produto produto(Long id) {
        return produtos.findById(id).orElseThrow(() -> new NaoEncontradoException("Produto não encontrado"));
    }

    public Cliente cliente(Long id) {
        return clientes.findById(id).orElseThrow(() -> new NaoEncontradoException("Cliente não encontrado"));
    }

    private static boolean preenchido(String s) {
        return s != null && !s.isBlank() && s.length() <= 120;
    }

    private static boolean valido(BigDecimal v) {
        return v != null && v.abs().compareTo(MAXIMO) <= 0;
    }

    private static void exigir(boolean condicao, String mensagem) {
        if (!condicao) {
            throw new IllegalArgumentException(mensagem);
        }
    }
}
