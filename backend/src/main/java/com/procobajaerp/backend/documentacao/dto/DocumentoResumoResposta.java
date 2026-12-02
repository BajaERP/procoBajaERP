package com.procobajaerp.backend.documentacao.dto;

import java.time.OffsetDateTime;
import java.util.List;

import com.procobajaerp.backend.documentacao.domain.ConfidencialidadeDocumento;

public record DocumentoResumoResposta(
        Long id,
        String driveFileId,
        String nome,
        String mimeType,
        Long tamanhoBytes,
        CategoriaDocumentoResposta categoria,
        ConfidencialidadeDocumento confidencialidade,
        boolean restritoASubsistemas,
        boolean ativo,
        OffsetDateTime enviadoALixeiraEm,
        UsuarioResumo enviadoPor,
        OffsetDateTime cadastradoNoErpEm,
        OffsetDateTime ultimaSincronizacaoEm,
        List<OpcoesDocumentosResposta.SubsistemaDocumentoResumo> subsistemasAssociados,
        List<OpcoesDocumentosResposta.SubsistemaDocumentoResumo> subsistemasAutorizados,
        CapacidadesDocumentoResposta capacidades) {

    public record UsuarioResumo(Long id, String nome) {
    }
}
