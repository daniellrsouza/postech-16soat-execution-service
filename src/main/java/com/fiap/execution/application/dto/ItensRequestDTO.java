package com.fiap.execution.application.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record ItensRequestDTO(@NotEmpty @Valid List<ItemSolicitadoDTO> itens) {
}
