package com.fiap.execution.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/** Serviço do catálogo da oficina (mão de obra). */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Servico {
    private String id;
    private String nome;
    private String descricao;
    private BigDecimal precoMaoDeObra;
    private String categoria;
    @Builder.Default
    private boolean ativo = true;
}
