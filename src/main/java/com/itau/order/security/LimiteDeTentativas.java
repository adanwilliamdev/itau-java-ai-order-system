package com.itau.order.security;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bloqueia uma chave depois de 5 tentativas sem acerto, por 15 minutos.
 * Fica em memória: zera ao reiniciar e não é compartilhado entre instâncias.
 */
@Component
public class LimiteDeTentativas {
    private static final int MAXIMO = 5;
    private static final Duration JANELA = Duration.ofMinutes(15);
    private static final int CAPACIDADE = 10_000;

    private record Registro(int tentativas, Instant expira) {}

    private final Map<String, Registro> registros = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Registro> maisAntigo) {
            return size() > CAPACIDADE;
        }
    };

    /** Conta a tentativa antes de conferir a senha, para pedidos simultâneos não furarem o limite. */
    public synchronized void tentar(String chave) {
        var agora = Instant.now();
        var atual = registros.get(chave);
        if (atual == null || agora.isAfter(atual.expira())) {
            atual = new Registro(0, agora);
        }
        if (atual.tentativas() >= MAXIMO) {
            throw new MuitasTentativasException();
        }
        registros.put(chave, new Registro(atual.tentativas() + 1, agora.plus(JANELA)));
    }

    public synchronized void acertou(String chave) {
        registros.remove(chave);
    }

    public synchronized void liberar(String prefixo) {
        registros.keySet().removeIf(chave -> chave.startsWith(prefixo));
    }
}
