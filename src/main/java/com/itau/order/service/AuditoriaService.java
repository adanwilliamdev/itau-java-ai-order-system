package com.itau.order.service;

import com.itau.order.model.Auditoria;
import com.itau.order.repository.AuditoriaRepository;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class AuditoriaService {
    private final AuditoriaRepository registros;

    public AuditoriaService(AuditoriaRepository registros) {
        this.registros = registros;
    }

    /**
     * Grava na mesma transação da ação: se ela falhar, o registro também é desfeito.
     * Sem usuário autenticado (carga dos dados iniciais), não há o que auditar.
     */
    public void registrar(String acao, String alvo) {
        var quem = SecurityContextHolder.getContext().getAuthentication();
        if (quem != null) {
            registros.save(new Auditoria(quem.getName(), acao, alvo));
        }
    }

    @Transactional(readOnly = true)
    public List<Auditoria> recentes() {
        return registros.findTop100ByOrderByIdDesc();
    }
}
