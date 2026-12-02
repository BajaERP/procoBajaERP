package com.procobajaerp.backend.pessoas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ConfirmarVinculoPresencaRequisicao(
        @NotNull(message = "Informe o Subsistema da época do registro.") Long subsistemaId,
        @NotBlank(message = "Informe a justificativa para confirmação do vínculo histórico.") @Size(max = 2000) String motivo) {
}
