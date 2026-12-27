package com.itau.order.config;

import com.itau.order.dto.Dtos.UsuarioForm;
import com.itau.order.enums.Papel;
import com.itau.order.service.UsuarioService;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Base64;

/** Cria o usuário "admin" quando o banco ainda não tem nenhum usuário. */
@Component
public class AdminInicial implements CommandLineRunner {
    private final UsuarioService usuarios;
    private final String senha;

    public AdminInicial(UsuarioService usuarios, @Value("${app.admin.password:}") String senha) {
        this.usuarios = usuarios;
        this.senha = senha;
    }

    @Override
    public void run(String... args) {
        if (!usuarios.vazio()) {
            return;
        }
        var inicial = senha;
        if (inicial.isBlank()) {
            var bytes = new byte[12];
            new SecureRandom().nextBytes(bytes);
            inicial = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            LoggerFactory.getLogger(getClass()).warn(
                    "Usuário criado: admin | senha gerada (aparece só esta vez): {}", inicial);
        }
        usuarios.criar(new UsuarioForm("admin", inicial, Papel.ADMIN));
    }
}
