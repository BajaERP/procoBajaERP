package com.procobajaerp.backend.documentacao.dto;

import java.time.OffsetDateTime;

import com.procobajaerp.backend.documentacao.domain.ConfidencialidadeDocumento;
import com.procobajaerp.backend.documentacao.domain.StatusExclusaoDocumento;

public record SolicitacaoExclusaoDocumentoResposta(
        Long id,
        Long documentoId,
        String documentoNome,
        ConfidencialidadeDocumento documentoConfidencialidade,
        boolean documentoAtivo,
        StatusExclusaoDocumento status,
        String motivo,
        DocumentoResumoResposta.UsuarioResumo solicitante,
        OffsetDateTime solicitadaEm,
        DocumentoResumoResposta.UsuarioResumo analisadaPor,
        OffsetDateTime analisadaEm,
        String justificativaDecisao,
        OffsetDateTime confirmadaNoDriveEm) {
}
