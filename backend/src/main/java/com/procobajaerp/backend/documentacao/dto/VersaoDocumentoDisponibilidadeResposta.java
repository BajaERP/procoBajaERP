package com.procobajaerp.backend.documentacao.dto;

import java.time.OffsetDateTime;

public record VersaoDocumentoDisponibilidadeResposta(
        Long id,
        String driveRevisionId,
        String rotuloVersao,
        OffsetDateTime modificadoNoDriveEm,
        DocumentoResumoResposta.UsuarioResumo modificadoPor,
        OffsetDateTime registradaNoErpEm,
        DocumentoResumoResposta.UsuarioResumo registradaPor,
        String observacoes,
        boolean disponivelNoDrive,
        String mensagemIndisponibilidade) {
}
