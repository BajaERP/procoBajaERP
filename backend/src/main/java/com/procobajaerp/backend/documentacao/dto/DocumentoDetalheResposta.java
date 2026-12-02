package com.procobajaerp.backend.documentacao.dto;

import java.time.OffsetDateTime;
import java.util.List;

import com.procobajaerp.backend.documentacao.domain.ConfidencialidadeDocumento;
import com.procobajaerp.backend.documentacao.domain.StatusExclusaoDocumento;

public record DocumentoDetalheResposta(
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
        DocumentoResumoResposta.UsuarioResumo enviadoPor,
        OffsetDateTime criadoNoDriveEm,
        OffsetDateTime cadastradoNoErpEm,
        OffsetDateTime ultimaSincronizacaoEm,
        List<OpcoesDocumentosResposta.SubsistemaDocumentoResumo> subsistemasAssociados,
        List<OpcoesDocumentosResposta.SubsistemaDocumentoResumo> subsistemasAutorizados,
        List<VersaoResumo> versoes,
        SolicitacaoExclusaoResumo ultimaSolicitacaoExclusao,
        CapacidadesDocumentoResposta capacidades) {

    public record VersaoResumo(
            Long id,
            String driveRevisionId,
            String rotuloVersao,
            OffsetDateTime modificadoNoDriveEm,
            DocumentoResumoResposta.UsuarioResumo modificadoPor,
            OffsetDateTime registradaNoErpEm,
            DocumentoResumoResposta.UsuarioResumo registradaPor,
            String observacoes) {
    }

    public record SolicitacaoExclusaoResumo(
            Long id,
            StatusExclusaoDocumento status,
            String motivo,
            DocumentoResumoResposta.UsuarioResumo solicitante,
            OffsetDateTime solicitadaEm,
            DocumentoResumoResposta.UsuarioResumo analisadaPor,
            OffsetDateTime analisadaEm,
            String justificativaDecisao,
            OffsetDateTime confirmadaNoDriveEm) {
    }
}
