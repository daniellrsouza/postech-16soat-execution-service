package com.fiap.execution.domain.model;

import java.math.BigDecimal;

/** Serviço ou peça do diagnóstico, com o preço do catálogo no momento do diagnóstico. */
public record ItemExecucao(TipoItem tipo, String itemId, String descricao, int quantidade, BigDecimal precoUnitario) {

    public ItemExecucao {
        if (tipo == null || itemId == null || itemId.isBlank()) {
            throw new IllegalArgumentException("Tipo e id do item são obrigatórios");
        }
        if (quantidade <= 0) {
            throw new IllegalArgumentException("Quantidade do item deve ser positiva");
        }
    }

    public boolean isPeca() {
        return tipo == TipoItem.PECA;
    }
}
