package com.procobajaerp.backend.pessoas.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;

import com.procobajaerp.backend.equipe.dto.Resumo;
import com.procobajaerp.backend.pessoas.domain.NivelRegistroPessoas;
import com.procobajaerp.backend.pessoas.domain.RegistroDisciplinar;

public record ObservacaoResposta(
        Long id,
        Resumo integrante,
        Resumo subsistemaReferencia,
        LocalDate dataOcorrencia,
        String descricao,
        NivelRegistroPessoas nivelAcesso,
        Resumo registradoPor,
        OffsetDateTime registradoEm) {

    public static ObservacaoResposta de(RegistroDisciplinar r) {
        return new ObservacaoResposta(
                r.getId(),
                Resumo.de(r.getUsuario()),
                r.getSubsistema() == null ? null : Resumo.de(r.getSubsistema()),
                r.getDataOcorrencia(),
                r.getDescricao(),
                r.getNivelAcesso(),
                Resumo.de(r.getRegistradoPor()),
                r.getRegistradoEm());
    }
}
