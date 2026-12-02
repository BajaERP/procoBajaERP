package com.procobajaerp.backend.pessoas.dto;

import java.time.OffsetDateTime;

import com.procobajaerp.backend.equipe.dto.Resumo;
import com.procobajaerp.backend.pessoas.domain.HistoricoParticipacaoEvento;

public record ItemHistoricoParticipacaoResposta(
        Long id,
        String acao,
        String dadosAnteriores,
        String dadosNovos,
        String motivo,
        Resumo alteradoPor,
        OffsetDateTime alteradoEm) {

    public static ItemHistoricoParticipacaoResposta de(HistoricoParticipacaoEvento h) {
        return new ItemHistoricoParticipacaoResposta(
                h.getId(),
                h.getAcao(),
                h.getDadosAnteriores(),
                h.getDadosNovos(),
                h.getMotivo(),
                Resumo.de(h.getAlteradoPor()),
                h.getAlteradoEm());
    }
}
