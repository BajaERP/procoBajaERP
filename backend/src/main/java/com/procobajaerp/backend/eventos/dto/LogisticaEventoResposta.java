package com.procobajaerp.backend.eventos.dto;

import java.time.OffsetDateTime;

import com.procobajaerp.backend.eventos.domain.TipoLogistica;

public record LogisticaEventoResposta(
        Long id,
        Long eventoId,
        TipoLogistica tipo,
        String descricao,
        String localReferencia,
        OffsetDateTime inicioEm,
        OffsetDateTime fimEm,
        Boolean transporteCompartilhado,
        String equipeParceira,
        boolean auxilioRecebido,
        String instituicaoAuxilio,
        String descricaoAuxilio,
        String observacoes) {
}
