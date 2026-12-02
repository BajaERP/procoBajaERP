package com.procobajaerp.backend.documentacao.dto;

import java.time.OffsetDateTime;
import java.util.Map;

public record HistoricoOperacaoDocumentoResposta(
        Long id,
        Long documentoId,
        String operacao,
        DocumentoResumoResposta.UsuarioResumo operadoPor,
        OffsetDateTime operadoEm,
        Map<String, Object> dadosAnteriores,
        Map<String, Object> dadosNovos) {
}
