package com.itau.order.controller;

import com.itau.order.dto.Dtos.*;
import com.itau.order.service.UsuarioService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class AuthController {
    private final UsuarioService service;

    public AuthController(UsuarioService service) {
        this.service = service;
    }

    @PostMapping("/auth/login")
    public Sessao entrar(@RequestBody Login dados) {
        return service.entrar(dados);
    }

    @GetMapping("/usuarios")
    public List<UsuarioView> listar() {
        return service.listar().stream().map(UsuarioView::de).toList();
    }

    @PostMapping("/usuarios")
    public UsuarioView criar(@RequestBody UsuarioForm form) {
        return UsuarioView.de(service.criar(form));
    }
}
