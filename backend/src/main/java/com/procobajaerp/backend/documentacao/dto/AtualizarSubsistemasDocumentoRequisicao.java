package com.procobajaerp.backend.documentacao.dto;

import java.util.List;

import jakarta.validation.constraints.NotNull;

public record AtualizarSubsistemasDocumentoRequisicao(
        @NotNull(message = "Informe os Subsistemas associados ao documento.") List<Long> subsistemaIds) {
}
