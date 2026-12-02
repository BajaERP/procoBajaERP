package com.procobajaerp.backend.pessoas.dto;

import jakarta.validation.constraints.NotBlank;

public record MotivoDiarioRequisicao(
        @NotBlank(message = "Informe o motivo.") String motivo) {
}
