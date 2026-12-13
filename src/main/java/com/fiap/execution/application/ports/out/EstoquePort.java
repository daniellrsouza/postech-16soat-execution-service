package com.fiap.execution.application.ports.out;

import com.fiap.execution.domain.model.ItemExecucao;

import java.util.List;

/** Movimentação atômica do estoque de peças. */
public interface EstoquePort {
    /**
     * Baixa todas as peças ou nenhuma.
     *
     * @throws com.fiap.execution.domain.exceptions.EstoqueInsuficienteException se faltar alguma
     */
    void baixar(List<ItemExecucao> pecas);

    void devolver(List<ItemExecucao> pecas);

    void entrada(String pecaId, int quantidade);
}
