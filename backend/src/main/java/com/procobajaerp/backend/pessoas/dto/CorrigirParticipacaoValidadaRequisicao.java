package com.procobajaerp.backend.pessoas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import com.procobajaerp.backend.pessoas.domain.SituacaoParticipacao;

public record CorrigirParticipacaoValidadaRequisicao(
        @NotNull(message = "Informe a nova situação da participação.") SituacaoParticipacao situacao,
        String justificativa,
        @NotBlank(message = "Informe o motivo da correção.") String motivo) {
}
