package com.fiap.execution.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MotivoRequestDTO(@NotBlank @Size(max = 500) String motivo) {
}
