package com.procobajaerp.backend.governanca.dto;

import jakarta.validation.constraints.NotBlank;

public record MotivoGovernancaRequisicao(
        @NotBlank(message = "Informe a justificativa da operação.") String motivo) {
}
