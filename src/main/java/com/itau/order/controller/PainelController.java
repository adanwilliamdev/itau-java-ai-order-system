package com.itau.order.controller;

import com.itau.order.dto.Dtos.*;
import com.itau.order.repository.EventoRepository;
import com.itau.order.service.AssistenteService;
import com.itau.order.service.AuditoriaService;
import com.itau.order.service.RelatorioService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api")
public class PainelController {
    private final RelatorioService relatorios;
    private final AssistenteService assistente;
    private final EventoRepository eventos;

    private final AuditoriaService auditoria;

    public PainelController(RelatorioService relatorios, AssistenteService assistente, EventoRepository eventos,
                            AuditoriaService auditoria) {
        this.auditoria = auditoria;
        this.relatorios = relatorios;
        this.assistente = assistente;
        this.eventos = eventos;
    }

    @GetMapping("/auditoria")
    public List<AuditoriaView> auditoria() {
        return auditoria.recentes().stream().map(AuditoriaView::de).toList();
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
    public Resposta perguntar(@Valid @RequestBody Pergunta pergunta) {
        return assistente.responder(pergunta);
    }

    @GetMapping("/relatorios/pedidos.csv")
    public void exportar(HttpServletResponse resposta) throws IOException {
        resposta.setContentType("text/csv; charset=UTF-8");
        resposta.setHeader("Content-Disposition", "attachment; filename=pedidos.csv");
        relatorios.csv(resposta.getWriter());
    }
}
