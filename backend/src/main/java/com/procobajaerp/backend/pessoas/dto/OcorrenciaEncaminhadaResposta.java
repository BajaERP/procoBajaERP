package com.procobajaerp.backend.pessoas.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;

import com.procobajaerp.backend.equipe.dto.Resumo;
import com.procobajaerp.backend.pessoas.domain.RegistroDisciplinar;

/** Confirmação resumida do encaminhamento; não devolve o relato confidencial ao Líder. */
public record OcorrenciaEncaminhadaResposta(
        Long id,
        Resumo integrante,
        Resumo subsistemaReferencia,
        LocalDate dataOcorrencia,
        OffsetDateTime registradoEm,
        boolean encaminhada,
        String mensagem) {

    public static OcorrenciaEncaminhadaResposta de(RegistroDisciplinar r) {
        return new OcorrenciaEncaminhadaResposta(
                r.getId(),
                Resumo.de(r.getUsuario()),
                r.getSubsistema() == null ? null : Resumo.de(r.getSubsistema()),
                r.getDataOcorrencia(),
                r.getRegistradoEm(),
                true,
                "Ocorrência encaminhada com sigilo para análise de Capitão e Gestores.");
    }
}
