package com.itau.order.controller;

import com.itau.order.dto.Dtos.*;
import com.itau.order.enums.StatusPedido;
import com.itau.order.service.PedidoService;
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
    public PedidoView criar(@RequestBody NovoPedido novo) {
        return PedidoView.de(service.criar(novo));
    }

    @PostMapping("/simular")
    public Orcamento simular(@RequestBody NovoPedido novo) {
        return service.simular(novo);
    }

    @GetMapping
    public List<PedidoView> listar(@RequestParam(name = "status", required = false) StatusPedido status,
                                   @RequestParam(name = "clienteId", required = false) Long clienteId) {
        return service.listar(status, clienteId).stream().map(PedidoView::de).toList();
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
