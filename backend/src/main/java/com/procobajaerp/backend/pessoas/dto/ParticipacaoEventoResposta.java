package com.procobajaerp.backend.pessoas.dto;

import java.time.OffsetDateTime;

import com.procobajaerp.backend.equipe.dto.Resumo;
import com.procobajaerp.backend.pessoas.domain.ParticipacaoEvento;
import com.procobajaerp.backend.pessoas.domain.SituacaoParticipacao;

public record ParticipacaoEventoResposta(
        Long id,
        Resumo usuario,
        SituacaoParticipacao situacao,
        String justificativa,
        Resumo registradaPor,
        OffsetDateTime registradaEm,
        boolean validada,
        Resumo validadaPor,
        OffsetDateTime validadoEm) {

    public static ParticipacaoEventoResposta de(ParticipacaoEvento p) {
        return new ParticipacaoEventoResposta(
                p.getId(),
                Resumo.de(p.getUsuario()),
                p.getSituacao(),
                p.getJustificativa(),
                Resumo.de(p.getRegistradaPor()),
                p.getRegistradaEm(),
                p.isValidada(),
                p.getValidadoPor() == null ? null : Resumo.de(p.getValidadoPor()),
                p.getValidadoEm());
    }
}
