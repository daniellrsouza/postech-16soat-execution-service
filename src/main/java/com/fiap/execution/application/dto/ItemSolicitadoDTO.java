package com.fiap.execution.application.dto;

import com.fiap.execution.domain.model.TipoItem;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Item escolhido pelo mecânico; descrição e preço vêm do catálogo. */
public record ItemSolicitadoDTO(@NotNull TipoItem tipo, @NotBlank String itemId, @Positive int quantidade) {
}
