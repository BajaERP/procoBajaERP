package com.procobajaerp.backend.pessoas.dto;

import java.time.OffsetDateTime;

import com.procobajaerp.backend.equipe.dto.Resumo;
import com.procobajaerp.backend.pessoas.domain.HistoricoObservacao;

public record ItemHistoricoObservacaoResposta(
        Long id,
        String descricaoAnterior,
        String motivo,
        Resumo alteradoPor,
        OffsetDateTime alteradoEm) {

    public static ItemHistoricoObservacaoResposta de(HistoricoObservacao h) {
        return new ItemHistoricoObservacaoResposta(
                h.getId(),
                h.getDescricaoAnterior(),
                h.getMotivo(),
                Resumo.de(h.getAlteradoPor()),
                h.getAlteradoEm());
    }
}
