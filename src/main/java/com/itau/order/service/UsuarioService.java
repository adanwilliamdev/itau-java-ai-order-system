package com.itau.order.service;

import com.itau.order.dto.Dtos.*;
import com.itau.order.enums.Papel;
import com.itau.order.model.Usuario;
import com.itau.order.repository.UsuarioRepository;
import com.itau.order.security.TokenService;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class UsuarioService {
    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final TokenService tokens;

    public UsuarioService(UsuarioRepository usuarios, PasswordEncoder encoder, TokenService tokens) {
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.tokens = tokens;
    }

    @Transactional(readOnly = true)
    public Sessao entrar(Login dados) {
        // A mesma mensagem para usuário inexistente e senha errada, para não revelar quem existe
        var erro = new BadCredentialsException("Usuário ou senha inválidos");
        if (dados == null || dados.login() == null || dados.senha() == null) {
            throw erro;
        }
        var usuario = usuarios.findByLogin(normalizar(dados.login()))
                .filter(u -> encoder.matches(dados.senha(), u.getSenhaHash()))
                .orElseThrow(() -> erro);
        return tokens.emitir(usuario);
    }

    public Usuario criar(UsuarioForm form) {
        if (form == null || form.login() == null || !normalizar(form.login()).matches("[a-z0-9._-]{3,40}")) {
            throw new IllegalArgumentException("Login: de 3 a 40 letras, números, ponto, hífen ou _");
        }
        // O BCrypt só considera os primeiros 72 bytes
        if (form.senha() == null || form.senha().length() < 8 || form.senha().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("A senha deve ter de 8 a 72 caracteres");
        }
        if (form.papel() == null) {
            throw new IllegalArgumentException("Informe o perfil");
        }
        var login = normalizar(form.login());
        if (usuarios.findByLogin(login).isPresent()) {
            throw new IllegalArgumentException("Já existe um usuário com esse login");
        }
        var usuario = new Usuario();
        usuario.setLogin(login);
        usuario.setSenhaHash(encoder.encode(form.senha()));
        usuario.setPapel(form.papel());
        return usuarios.save(usuario);
    }

    @Transactional(readOnly = true)
    public List<Usuario> listar() {
        return usuarios.findAll();
    }

    @Transactional(readOnly = true)
    public boolean vazio() {
        return usuarios.findAll().isEmpty();
    }

    private static String normalizar(String login) {
        return login.trim().toLowerCase();
    }
}
