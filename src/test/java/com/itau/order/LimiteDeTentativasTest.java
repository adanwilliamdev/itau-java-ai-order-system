package com.itau.order;

import com.itau.order.security.LimiteDeTentativas;
import com.itau.order.security.MuitasTentativasException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

class LimiteDeTentativasTest {
    @Test
    void inundarComOutrasChavesNaoApagaOBloqueio() {
        var limite = new LimiteDeTentativas();
        for (int i = 0; i < 5; i++) {
            limite.tentar("alvo");
        }
        for (int i = 0; i < 10_050; i++) {
            limite.tentar("outra" + i);
        }
        assertThrows(MuitasTentativasException.class, () -> limite.tentar("alvo"));
    }
}
