package com.procobajaerp.backend.pessoas.dto;

import jakarta.validation.constraints.NotBlank;

public record RevogarAdvertenciaRequisicao(
        @NotBlank(message = "Informe a justificativa da revogação.") String motivo) {
}
