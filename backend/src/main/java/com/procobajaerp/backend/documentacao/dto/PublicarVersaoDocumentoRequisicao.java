package com.procobajaerp.backend.documentacao.dto;

import jakarta.validation.constraints.Size;

public record PublicarVersaoDocumentoRequisicao(
        @Size(max = 120, message = "O rótulo da versão deve ter no máximo 120 caracteres.") String rotuloVersao,
        String observacoes) {
}
