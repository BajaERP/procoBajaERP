package com.procobajaerp.backend.governanca.dto;

import java.time.OffsetDateTime;

import com.procobajaerp.backend.equipe.dto.Resumo;
import com.procobajaerp.backend.governanca.domain.HistoricoEdicaoGovernanca;

public record ItemHistoricoEdicaoResposta(
        Long id,
        String resumoAlteracao,
        Resumo editadoPor,
        OffsetDateTime registradoEm) {

    public static ItemHistoricoEdicaoResposta de(HistoricoEdicaoGovernanca h) {
        return new ItemHistoricoEdicaoResposta(
                h.getId(),
                h.getResumoAlteracao(),
                Resumo.de(h.getEditadoPor()),
                h.getRegistradoEm());
    }
}
