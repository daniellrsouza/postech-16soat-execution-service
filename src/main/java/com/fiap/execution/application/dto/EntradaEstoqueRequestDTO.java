package com.fiap.execution.application.dto;

import jakarta.validation.constraints.Positive;

public record EntradaEstoqueRequestDTO(@Positive int quantidade) {
}
