package com.procobajaerp.backend.pessoas.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;

import com.procobajaerp.backend.equipe.dto.Resumo;
import com.procobajaerp.backend.pessoas.domain.RegistroPresenca;
import com.procobajaerp.backend.pessoas.domain.SituacaoPresenca;

public record RegistroPresencaResposta(
        Long id,
        Resumo usuario,
        Resumo subsistema,
        LocalDate dataRegistro,
        String turno,
        LocalTime horaInicio,
        LocalTime horaFim,
        LocalDate dataSaida,
        long duracaoMinutos,
        SituacaoPresenca situacao,
        String justificativa,
        String observacoes,
        boolean vinculoEmRevisao,
        String motivoConfirmacaoVinculo,
        Resumo registradoPor,
        OffsetDateTime registradoEm,
        boolean validado,
        Resumo validadoPor,
        OffsetDateTime validadoEm) {

    public static RegistroPresencaResposta de(RegistroPresenca r) {
        return new RegistroPresencaResposta(
                r.getId(),
                Resumo.de(r.getUsuario()),
                r.getSubsistema() == null ? null : Resumo.de(r.getSubsistema()),
                r.getDataRegistro(),
                r.getTurno(),
                r.getHoraInicio(),
                r.getHoraFim(),
                r.getDataSaida(),
                r.duracaoMinutos(),
                r.getSituacao(),
                r.getJustificativa(),
                r.getObservacoes(),
                r.isVinculoEmRevisao(),
                r.getMotivoConfirmacaoVinculo(),
                Resumo.de(r.getRegistradoPor()),
                r.getRegistradoEm(),
                r.isValidado(),
                r.getValidadoPor() == null ? null : Resumo.de(r.getValidadoPor()),
                r.getValidadoEm());
    }
}
