package com.procobajaerp.backend.documentacao.dto;

import java.util.List;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.procobajaerp.backend.documentacao.domain.ConfidencialidadeDocumento;

public record EnvioDocumentoMetadadosRequisicao(
        @Size(max = 255, message = "O nome do documento deve ter no máximo 255 caracteres.") String nome,
        @NotNull(message = "Informe a categoria do documento.") Long categoriaId,
        @NotNull(message = "Informe a confidencialidade do documento.") ConfidencialidadeDocumento confidencialidade,
        boolean restritoASubsistemas,
        List<Long> subsistemasAutorizadosIds,
        List<Long> subsistemasAssociadosIds,
        String rotuloVersao,
        String observacoes) {
}
