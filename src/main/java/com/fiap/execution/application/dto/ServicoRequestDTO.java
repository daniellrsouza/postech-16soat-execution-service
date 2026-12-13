package com.fiap.execution.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public record ServicoRequestDTO(@NotBlank String nome, String descricao,
                                @NotNull @PositiveOrZero BigDecimal precoMaoDeObra, String categoria) {
}
