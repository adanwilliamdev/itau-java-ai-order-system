package com.itau.order.service;

import com.itau.order.exception.ConflitoException;
import com.itau.order.exception.NaoEncontradoException;
import com.itau.order.dto.Dtos.*;
import com.itau.order.enums.Papel;
import com.itau.order.model.Usuario;
import com.itau.order.repository.UsuarioRepository;
import com.itau.order.security.LimiteDeTentativas;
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
    /** Conferido quando o login não existe, para o tempo de resposta não revelar isso. */
    private final String hashFicticio;
    private static final int MAXIMO_POR_ORIGEM = 30;

    private final LimiteDeTentativas limite;
    private final AuditoriaService auditoria;

    public UsuarioService(UsuarioRepository usuarios, PasswordEncoder encoder, TokenService tokens,
                          LimiteDeTentativas limite, AuditoriaService auditoria) {
        this.auditoria = auditoria;
        this.limite = limite;
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.tokens = tokens;
        this.hashFicticio = encoder.encode(java.util.UUID.randomUUID().toString());
    }

    @Transactional(readOnly = true)
    public Sessao entrar(Login dados, String origem) {
        // A mesma mensagem para usuário inexistente e senha errada, para não revelar quem existe
        var erro = new BadCredentialsException("Usuário ou senha inválidos");
        if (dados == null || dados.login() == null || dados.senha() == null) {
            throw erro;
        }
        var login = normalizar(dados.login());
        if (login.length() > 40) {
            throw erro;
        }
        // Por login e endereço: quem erra de outro lugar não bloqueia o dono da conta
        var chave = "login:" + login + "@" + origem;
        // Limite também por endereço, contra quem testa muitos logins diferentes
        var chaveOrigem = "origem:" + origem;
        limite.tentar(chaveOrigem, MAXIMO_POR_ORIGEM);
        limite.tentar(chave);
        var encontrado = usuarios.findByLogin(login);
        boolean confere = encoder.matches(dados.senha(),
                encontrado.map(Usuario::getSenhaHash).orElse(hashFicticio));
        var usuario = encontrado.filter(u -> confere && u.isAtivo()).orElseThrow(() -> erro);
        limite.acertou(chave);
        limite.devolver(chaveOrigem);
        return tokens.emitir(usuario);
    }

    /** Encerra todas as sessões do usuário, em qualquer aparelho. */
    public void sair(String login) {
        porLogin(login).encerrarSessoes();
    }

    /** Devolve um token novo: os anteriores deixam de valer. */
    public Sessao trocarSenha(String login, TrocaSenha dados) {
        var usuario = porLogin(login);
        var chave = "senha:" + login;
        limite.tentar(chave);
        if (dados == null || dados.senhaAtual() == null
                || !encoder.matches(dados.senhaAtual(), usuario.getSenhaHash())) {
            throw new IllegalArgumentException("Senha atual incorreta");
        }
        limite.acertou(chave);
        validarSenha(dados.novaSenha());
        if (encoder.matches(dados.novaSenha(), usuario.getSenhaHash())) {
            throw new IllegalArgumentException("A nova senha precisa ser diferente da atual");
        }
        usuario.setSenhaHash(encoder.encode(dados.novaSenha()));
        usuario.encerrarSessoes();
        auditoria.registrar("Senha trocada", login);
        return tokens.emitir(usuario);
    }

    public Usuario definirAtivo(Long id, Boolean ativo, String quemPede) {
        if (ativo == null) {
            throw new IllegalArgumentException("Informe ativo: true ou false");
        }
        var usuario = usuarios.findById(id)
                .orElseThrow(() -> new NaoEncontradoException("Usuário não encontrado"));
        if (!ativo && usuario.getLogin().equals(quemPede)) {
            throw new ConflitoException("Você não pode desativar o próprio usuário");
        }
        if (usuario.isAtivo() != ativo) {
            usuario.setAtivo(ativo);
            usuario.encerrarSessoes();
            auditoria.registrar(ativo ? "Usuário reativado" : "Usuário desativado", usuario.getLogin());
        }
        return usuario;
    }

    public Usuario criar(UsuarioForm form) {
        if (form == null || form.login() == null || !normalizar(form.login()).matches("[a-z0-9._-]{3,40}")) {
            throw new IllegalArgumentException("Login: de 3 a 40 letras, números, ponto, hífen ou _");
        }
        validarSenha(form.senha());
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
        var salvo = usuarios.save(usuario);
        auditoria.registrar("Usuário criado", login + " (" + form.papel() + ")");
        return salvo;
    }

    @Transactional(readOnly = true)
    public List<Usuario> listar() {
        return usuarios.findAll();
    }

    @Transactional(readOnly = true)
    public boolean vazio() {
        return usuarios.findAll().isEmpty();
    }

    /** Para quem esqueceu a senha. A própria senha só muda informando a atual. */
    public void redefinirSenha(Long id, String novaSenha, String quemPede) {
        var usuario = usuarios.findById(id)
                .orElseThrow(() -> new NaoEncontradoException("Usuário não encontrado"));
        if (usuario.getLogin().equals(quemPede)) {
            throw new ConflitoException("Para a sua própria senha, use \"Trocar senha\"");
        }
        validarSenha(novaSenha);
        usuario.setSenhaHash(encoder.encode(novaSenha));
        usuario.encerrarSessoes();
        limite.liberar("login:" + usuario.getLogin() + "@");
        auditoria.registrar("Senha redefinida", usuario.getLogin());
    }

    private Usuario porLogin(String login) {
        return usuarios.findByLogin(login)
                .orElseThrow(() -> new NaoEncontradoException("Usuário não encontrado"));
    }

    private static void validarSenha(String senha) {
        // O BCrypt só considera os primeiros 72 bytes
        if (senha == null || senha.length() < 8
                || senha.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("A senha deve ter de 8 a 72 caracteres");
        }
    }

    private static String normalizar(String login) {
        return login.trim().toLowerCase();
    }
}
