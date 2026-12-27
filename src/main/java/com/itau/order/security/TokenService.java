package com.itau.order.security;

import com.itau.order.dto.Dtos.Sessao;
import com.itau.order.model.Usuario;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

@Service
public class TokenService {
    private static final Duration VALIDADE = Duration.ofHours(2);

    private final JwtEncoder encoder;

    public TokenService(JwtEncoder encoder) {
        this.encoder = encoder;
    }

    public Sessao emitir(Usuario usuario) {
        var agora = Instant.now();
        var claims = JwtClaimsSet.builder()
                .subject(usuario.getLogin())
                .claim("papel", usuario.getPapel().name())
                .claim("versao", usuario.getVersaoToken())
                .issuedAt(agora)
                .expiresAt(agora.plus(VALIDADE))
                .build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        var token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new Sessao(token, usuario.getLogin(), usuario.getPapel(), VALIDADE.toSeconds());
    }
}
