package com.fiap.execution.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/** Peça ou insumo com estoque (antigo contexto de estoque da Fase 3). */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Peca {
    private String id;
    private String nome;
    private String descricao;
    private BigDecimal precoVenda;
    private int quantidadeEstoque;
    private int quantidadeMinima;
    @Builder.Default
    private boolean ativo = true;

    public boolean estoqueAbaixoDoMinimo() {
        return quantidadeEstoque < quantidadeMinima;
    }
}
