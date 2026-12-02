package com.procobajaerp.backend.documentacao.dto;

import java.time.OffsetDateTime;

public record ItemPastaDriveResposta(
        String driveFileId,
        String pastaId,
        String nome,
        String mimeType,
        Long tamanhoBytes,
        OffsetDateTime criadoEm,
        boolean jaImportado,
        Long documentoExistenteId) {
}
