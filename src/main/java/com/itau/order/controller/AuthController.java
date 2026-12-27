package com.itau.order.controller;

import com.itau.order.dto.Dtos.*;
import com.itau.order.service.UsuarioService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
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
    public Sessao entrar(@RequestBody Login dados, HttpServletRequest pedido) {
        return service.entrar(dados, pedido.getRemoteAddr());
    }

    @PostMapping("/auth/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void sair(Authentication quem) {
        service.sair(quem.getName());
    }

    @PutMapping("/auth/senha")
    public Sessao trocarSenha(@RequestBody TrocaSenha dados, Authentication quem) {
        return service.trocarSenha(quem.getName(), dados);
    }

    @PutMapping("/usuarios/{id}/senha")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void redefinirSenha(@PathVariable("id") Long id, @Valid @RequestBody NovaSenha dados, Authentication quem) {
        service.redefinirSenha(id, dados.novaSenha(), quem.getName());
    }

    @PutMapping("/usuarios/{id}/ativo")
    public UsuarioView definirAtivo(@PathVariable("id") Long id, @Valid @RequestBody Situacao dados, Authentication quem) {
        return UsuarioView.de(service.definirAtivo(id, dados.ativo(), quem.getName()));
    }

    @GetMapping("/usuarios")
    public List<UsuarioView> listar() {
        return service.listar().stream().map(UsuarioView::de).toList();
    }

    @PostMapping("/usuarios")
    public UsuarioView criar(@Valid @RequestBody UsuarioForm form) {
        return UsuarioView.de(service.criar(form));
    }
}
