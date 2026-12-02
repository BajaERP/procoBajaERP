package com.procobajaerp.backend.pessoas.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;

import com.procobajaerp.backend.equipe.dto.Resumo;
import com.procobajaerp.backend.pessoas.domain.NivelRegistroPessoas;
import com.procobajaerp.backend.pessoas.domain.RegistroDisciplinar;

public record OcorrenciaResposta(
        Long id,
        Resumo integrante,
        Resumo subsistemaReferencia,
        LocalDate dataOcorrencia,
        String descricao,
        NivelRegistroPessoas nivelAcesso,
        Resumo registradoPor,
        OffsetDateTime registradoEm,
        boolean encerrada,
        Resumo encerradoPor,
        OffsetDateTime encerradoEm,
        String motivoEncerramento) {

    public static OcorrenciaResposta de(RegistroDisciplinar r) {
        return new OcorrenciaResposta(
                r.getId(),
                Resumo.de(r.getUsuario()),
                r.getSubsistema() == null ? null : Resumo.de(r.getSubsistema()),
                r.getDataOcorrencia(),
                r.getDescricao(),
                r.getNivelAcesso(),
                Resumo.de(r.getRegistradoPor()),
                r.getRegistradoEm(),
                r.getEncerradoEm() != null,
                r.getEncerradoPor() == null ? null : Resumo.de(r.getEncerradoPor()),
                r.getEncerradoEm(),
                r.getMotivoEncerramento());
    }
}
