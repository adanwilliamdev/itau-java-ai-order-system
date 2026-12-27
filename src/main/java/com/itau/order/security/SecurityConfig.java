package com.itau.order.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.itau.order.repository.UsuarioRepository;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

import static org.springframework.security.web.util.matcher.AntPathRequestMatcher.antMatcher;

@Configuration
@OpenAPIDefinition(security = @SecurityRequirement(name = "bearer"))
@SecurityScheme(name = "bearer", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filtros(HttpSecurity http,
                                       @Value("${spring.h2.console.enabled:false}") boolean consoleH2) throws Exception {
        var papeis = new JwtGrantedAuthoritiesConverter();
        papeis.setAuthoritiesClaimName("papel");
        papeis.setAuthorityPrefix("ROLE_");
        var conversor = new JwtAuthenticationConverter();
        conversor.setJwtGrantedAuthoritiesConverter(papeis);

        http
            // Sem cookies de sessão: o token vai no cabeçalho, então CSRF não se aplica
            .csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .headers(h -> h.frameOptions(f -> f.sameOrigin()))
            .authorizeHttpRequests(a -> {
                a.requestMatchers(antMatcher("/"), antMatcher("/index.html"), antMatcher("/app.js"),
                        antMatcher("/app.css"), antMatcher("/error"), antMatcher("/swagger-ui.html"),
                        antMatcher("/swagger-ui/**"), antMatcher("/api-docs/**"),
                        antMatcher(HttpMethod.POST, "/api/auth/login")).permitAll();
                if (consoleH2) {
                    a.requestMatchers(antMatcher("/h2-console/**")).permitAll();
                }
                a.requestMatchers(antMatcher("/api/usuarios/**")).hasRole("ADMIN");
                for (var rota : new String[]{"/api/produtos/**", "/api/clientes/**", "/api/cupons/**"}) {
                    a.requestMatchers(antMatcher(HttpMethod.POST, rota), antMatcher(HttpMethod.PUT, rota))
                            .hasRole("ADMIN");
                }
                a.anyRequest().authenticated();
            })
            .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(conversor)));
        return http.build();
    }

    @Bean
    public SecretKey chaveJwt(@Value("${app.jwt.secret:}") String segredo) {
        byte[] bytes;
        if (segredo.isBlank()) {
            bytes = new byte[32];
            new SecureRandom().nextBytes(bytes);
            LoggerFactory.getLogger(getClass())
                    .warn("JWT_SECRET não definido: usando chave temporária (os logins caem ao reiniciar)");
        } else {
            bytes = segredo.getBytes(StandardCharsets.UTF_8);
            if (bytes.length < 32) {
                throw new IllegalStateException("JWT_SECRET precisa ter pelo menos 32 caracteres");
            }
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey chave) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(chave));
    }

    @Bean
    public JwtDecoder jwtDecoder(SecretKey chave, UsuarioRepository usuarios) {
        var decoder = NimbusJwtDecoder.withSecretKey(chave).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefault(), sessaoAtiva(usuarios)));
        return decoder;
    }

    /** Recusa o token de usuário desativado ou emitido antes de logout ou troca de senha. */
    private static OAuth2TokenValidator<Jwt> sessaoAtiva(UsuarioRepository usuarios) {
        return jwt -> {
            boolean valida = jwt.getClaim("versao") instanceof Number versao
                    && usuarios.findByLogin(jwt.getSubject())
                            .filter(u -> u.isAtivo() && u.getVersaoToken() == versao.intValue())
                            .isPresent();
            return valida ? OAuth2TokenValidatorResult.success()
                    : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Sessão encerrada", null));
        };
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
