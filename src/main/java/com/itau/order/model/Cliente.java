package com.itau.order.model;

import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.Set;
import jakarta.persistence.*;

@Entity
public class Cliente {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    private Long versao;

    private String nome;

    private String email;

    private String telefone;

    @Column(precision = 12, scale = 2)
    private BigDecimal credito = BigDecimal.ZERO;

    @ElementCollection(fetch = FetchType.EAGER)
    private Set<String> preferenciasNotificacao = new LinkedHashSet<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getVersao() { return versao; }
    public void setVersao(Long versao) { this.versao = versao; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getTelefone() { return telefone; }
    public void setTelefone(String telefone) { this.telefone = telefone; }
    public BigDecimal getCredito() { return credito; }
    public void setCredito(BigDecimal credito) { this.credito = credito; }
    public Set<String> getPreferenciasNotificacao() { return preferenciasNotificacao; }
    public void setPreferenciasNotificacao(Set<String> preferenciasNotificacao) { this.preferenciasNotificacao = preferenciasNotificacao; }
}
