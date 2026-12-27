package com.itau.order.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** Quem fez o quê. Só é inserida: não há edição nem exclusão pela aplicação. */
@Entity
public class Auditoria {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private LocalDateTime quando;
    private String quem;
    private String acao;
    private String alvo;

    protected Auditoria() {}

    public Auditoria(String quem, String acao, String alvo) {
        this.quando = LocalDateTime.now();
        this.quem = quem;
        this.acao = acao;
        this.alvo = alvo;
    }

    public LocalDateTime getQuando() { return quando; }
    public String getQuem() { return quem; }
    public String getAcao() { return acao; }
    public String getAlvo() { return alvo; }
}
