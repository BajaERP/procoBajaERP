package com.procobajaerp.backend.documentacao.dto;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.procobajaerp.backend.documentacao.domain.ConfidencialidadeDocumento;

public record ImportarDocumentoRequisicao(
        @NotBlank(message = "Informe o identificador do arquivo no Google Drive.") String driveFileId,
        @Size(max = 255, message = "O nome do documento deve ter no máximo 255 caracteres.") String nome,
        @NotNull(message = "Informe a categoria do documento.") Long categoriaId,
        @NotNull(message = "Informe a confidencialidade do documento.") ConfidencialidadeDocumento confidencialidade,
        boolean restritoASubsistemas,
        List<Long> subsistemasAutorizadosIds,
        List<Long> subsistemasAssociadosIds,
        String observacoes) {
}
