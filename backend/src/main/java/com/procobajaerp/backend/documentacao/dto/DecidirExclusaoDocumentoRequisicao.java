package com.procobajaerp.backend.documentacao.dto;

import jakarta.validation.constraints.NotNull;

public record DecidirExclusaoDocumentoRequisicao(
        @NotNull(message = "Informe a decisão (APROVAR ou REPROVAR).") DecisaoExclusaoDocumento decisao,
        String justificativa) {
}
