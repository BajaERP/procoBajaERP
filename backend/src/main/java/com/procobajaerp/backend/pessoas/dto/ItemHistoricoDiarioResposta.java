package com.procobajaerp.backend.pessoas.dto;

import java.time.OffsetDateTime;

import com.procobajaerp.backend.equipe.dto.Resumo;
import com.procobajaerp.backend.pessoas.domain.HistoricoDiarioAtividade;
import com.procobajaerp.backend.pessoas.domain.StatusDiario;

public record ItemHistoricoDiarioResposta(
        Long id,
        StatusDiario statusAnterior,
        StatusDiario statusNovo,
        String versaoEnviada,
        String motivo,
        Resumo alteradoPor,
        OffsetDateTime alteradoEm) {

    public static ItemHistoricoDiarioResposta de(HistoricoDiarioAtividade h) {
        return new ItemHistoricoDiarioResposta(
                h.getId(),
                h.getStatusAnterior(),
                h.getStatusNovo(),
                h.getDescricaoAnterior(),
                h.getMotivo(),
                Resumo.de(h.getAlteradoPor()),
                h.getAlteradoEm());
    }
}
