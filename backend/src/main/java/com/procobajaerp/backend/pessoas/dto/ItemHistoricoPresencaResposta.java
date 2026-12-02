package com.procobajaerp.backend.pessoas.dto;

import java.time.OffsetDateTime;

import com.procobajaerp.backend.equipe.dto.Resumo;
import com.procobajaerp.backend.pessoas.domain.HistoricoRegistroPresenca;

public record ItemHistoricoPresencaResposta(
        Long id,
        String acao,
        Resumo alteradoPor,
        OffsetDateTime alteradoEm,
        String motivo,
        String dadosAnterioresJson,
        String dadosNovosJson) {

    public static ItemHistoricoPresencaResposta de(HistoricoRegistroPresenca h) {
        return new ItemHistoricoPresencaResposta(
                h.getId(),
                h.getAcao(),
                Resumo.de(h.getAlteradoPor()),
                h.getAlteradoEm(),
                h.getMotivo(),
                h.getDadosAnteriores(),
                h.getDadosNovos());
    }
}
