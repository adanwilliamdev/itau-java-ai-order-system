package com.itau.order.controller;

import com.itau.order.dto.Dtos.*;
import com.itau.order.repository.EventoRepository;
import com.itau.order.service.AssistenteService;
import com.itau.order.service.RelatorioService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class PainelController {
    private final RelatorioService relatorios;
    private final AssistenteService assistente;
    private final EventoRepository eventos;

    public PainelController(RelatorioService relatorios, AssistenteService assistente, EventoRepository eventos) {
        this.relatorios = relatorios;
        this.assistente = assistente;
        this.eventos = eventos;
    }

    @GetMapping("/dashboard")
    public Dashboard dashboard() {
        return relatorios.dashboard();
    }

    @GetMapping("/notificacoes")
    public List<EventoView> notificacoes() {
        return eventos.findTop50ByCanalIsNotNullOrderByIdDesc().stream().map(EventoView::de).toList();
    }

    @PostMapping("/assistente")
    public Resposta perguntar(@RequestBody Pergunta pergunta) {
        return assistente.responder(pergunta);
    }

    @GetMapping("/relatorios/pedidos.csv")
    public ResponseEntity<String> exportar() {
        return ResponseEntity.ok()
                .header("Content-Type", "text/csv; charset=UTF-8")
                .header("Content-Disposition", "attachment; filename=pedidos.csv")
                .body("\uFEFF" + relatorios.csv());
    }
}
