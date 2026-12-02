package com.procobajaerp.backend.documentacao.dto;

import java.util.List;

import jakarta.validation.constraints.NotNull;

import com.procobajaerp.backend.documentacao.domain.ConfidencialidadeDocumento;

public record ReclassificarDocumentoRequisicao(
        @NotNull(message = "Informe a nova confidencialidade.") ConfidencialidadeDocumento confidencialidade,
        boolean restritoASubsistemas,
        List<Long> subsistemasAutorizadosIds,
        boolean confirmouConferenciaConteudoEHistorico,
        String motivo) {
}
