package com.itau.order.controller;

import com.itau.order.dto.Dtos.*;
import com.itau.order.enums.StatusPedido;
import com.itau.order.service.PedidoService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/pedidos")
public class PedidoController {
    private final PedidoService service;

    public PedidoController(PedidoService service) {
        this.service = service;
    }

    @PostMapping
    public PedidoView criar(@Valid @RequestBody NovoPedido novo) {
        return PedidoView.de(service.criar(novo));
    }

    @PostMapping("/simular")
    public Orcamento simular(@Valid @RequestBody NovoPedido novo) {
        return service.simular(novo);
    }

    @GetMapping
    public Pagina<PedidoView> listar(@RequestParam(name = "status", required = false) StatusPedido status,
                                     @RequestParam(name = "clienteId", required = false) Long clienteId,
                                     @RequestParam(name = "busca", required = false) String busca,
                                     @RequestParam(name = "pagina", defaultValue = "0") int pagina,
                                     @RequestParam(name = "tamanho", defaultValue = "10") int tamanho) {
        var r = service.paginar(status, clienteId, busca, pagina, tamanho);
        return new Pagina<>(r.getContent().stream().map(PedidoView::de).toList(), r.getNumber(),
                r.getSize(), r.getTotalElements(), r.getTotalPages());
    }

    @GetMapping("/{id}")
    public PedidoView buscar(@PathVariable("id") Long id) {
        return PedidoView.de(service.buscar(id));
    }

    @GetMapping("/{id}/historico")
    public List<EventoView> historico(@PathVariable("id") Long id) {
        return service.historico(id).stream().map(EventoView::de).toList();
    }

    @PutMapping("/{id}/proximo-estado")
    public PedidoView avancar(@PathVariable("id") Long id) {
        return PedidoView.de(service.avancar(id));
    }

    @PutMapping("/{id}/cancelar")
    public PedidoView cancelar(@PathVariable("id") Long id) {
        return PedidoView.de(service.cancelar(id));
    }
}
