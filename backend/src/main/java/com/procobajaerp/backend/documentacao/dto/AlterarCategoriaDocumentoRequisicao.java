package com.procobajaerp.backend.documentacao.dto;

import jakarta.validation.constraints.NotNull;

public record AlterarCategoriaDocumentoRequisicao(
        @NotNull(message = "Informe a nova categoria do documento.") Long categoriaId) {
}
