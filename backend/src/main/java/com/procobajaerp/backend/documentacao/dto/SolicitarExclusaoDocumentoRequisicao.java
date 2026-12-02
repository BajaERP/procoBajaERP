package com.procobajaerp.backend.documentacao.dto;

import jakarta.validation.constraints.NotBlank;

public record SolicitarExclusaoDocumentoRequisicao(
        @NotBlank(message = "Informe o motivo da solicitação de exclusão.") String motivo) {
}
