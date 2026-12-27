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

    private final Map<String, Registro> registros = new LinkedHashMap<>();

    /** Conta a tentativa antes de conferir a senha, para pedidos simultâneos não furarem o limite. */
    public void tentar(String chave) {
        tentar(chave, MAXIMO);
    }

    public synchronized void tentar(String chave, int maximo) {
        var agora = Instant.now();
        var atual = registros.get(chave);
        if (atual == null || agora.isAfter(atual.expira())) {
            atual = new Registro(0, agora);
        }
        if (atual.tentativas() >= maximo) {
            throw new MuitasTentativasException();
        }
        if (!registros.containsKey(chave) && registros.size() >= CAPACIDADE) {
            abrirEspaco(agora);
        }
        registros.put(chave, new Registro(atual.tentativas() + 1, agora.plus(JANELA)));
    }

    /** Descarta primeiro os vencidos e depois quem não está bloqueado. */
    private void abrirEspaco(Instant agora) {
        registros.values().removeIf(r -> agora.isAfter(r.expira()));
        if (registros.size() < CAPACIDADE) {
            return;
        }
        var vitima = registros.entrySet().stream()
                .filter(e -> e.getValue().tentativas() < MAXIMO)
                .map(Map.Entry::getKey)
                .findFirst()
                .orElseGet(() -> registros.keySet().iterator().next());
        registros.remove(vitima);
    }

    /** Desfaz uma tentativa que deu certo, sem zerar os erros já contados. */
    public synchronized void devolver(String chave) {
        registros.computeIfPresent(chave, (k, r) ->
                r.tentativas() <= 1 ? null : new Registro(r.tentativas() - 1, r.expira()));
    }

    public synchronized void acertou(String chave) {
        registros.remove(chave);
    }

    public synchronized void liberar(String prefixo) {
        registros.keySet().removeIf(chave -> chave.startsWith(prefixo));
    }
}
