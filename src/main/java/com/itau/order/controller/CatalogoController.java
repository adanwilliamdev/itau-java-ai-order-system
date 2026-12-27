package com.itau.order.controller;

import com.itau.order.dto.Dtos.*;
import com.itau.order.service.CatalogoService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class CatalogoController {
    private final CatalogoService service;

    public CatalogoController(CatalogoService service) {
        this.service = service;
    }

    @GetMapping("/produtos")
    public List<ProdutoView> produtos() {
        return service.produtos().stream().map(ProdutoView::de).toList();
    }

    @PostMapping("/produtos")
    public ProdutoView criarProduto(@Valid @RequestBody ProdutoForm form) {
        return ProdutoView.de(service.salvarProduto(null, form));
    }

    @PutMapping("/produtos/{id}")
    public ProdutoView atualizarProduto(@PathVariable("id") Long id, @Valid @RequestBody ProdutoForm form) {
        return ProdutoView.de(service.salvarProduto(id, form));
    }

    @PostMapping("/produtos/{id}/repor")
    public ProdutoView repor(@PathVariable("id") Long id, @Valid @RequestBody Reposicao r) {
        return ProdutoView.de(service.repor(id, r.quantidade()));
    }

    @GetMapping("/clientes")
    public List<ClienteView> clientes() {
        return service.clientes().stream().map(ClienteView::de).toList();
    }

    @PostMapping("/clientes")
    public ClienteView criarCliente(@Valid @RequestBody ClienteForm form) {
        return ClienteView.de(service.salvarCliente(null, form));
    }

    @PutMapping("/clientes/{id}")
    public ClienteView atualizarCliente(@PathVariable("id") Long id, @Valid @RequestBody ClienteForm form) {
        return ClienteView.de(service.salvarCliente(id, form));
    }

    @PostMapping("/clientes/{id}/credito")
    public ClienteView recarregar(@PathVariable("id") Long id, @Valid @RequestBody Recarga r) {
        return ClienteView.de(service.recarregar(id, r.valor()));
    }

    @GetMapping("/cupons")
    public List<CupomView> cupons() {
        return service.cupons().stream().map(CupomView::de).toList();
    }

    @PostMapping("/cupons")
    public CupomView criarCupom(@Valid @RequestBody CupomForm form) {
        return CupomView.de(service.criarCupom(form));
    }
}
