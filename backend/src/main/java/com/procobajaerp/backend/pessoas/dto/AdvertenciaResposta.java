package com.procobajaerp.backend.pessoas.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;

import com.procobajaerp.backend.equipe.dto.Resumo;
import com.procobajaerp.backend.pessoas.domain.RegistroDisciplinar;
import com.procobajaerp.backend.pessoas.domain.SituacaoAdvertencia;

public record AdvertenciaResposta(
        Long id,
        Resumo destinatario,
        SituacaoAdvertencia situacao,
        LocalDate dataOcorrencia,
        String motivoFormal,
        String textoFormal,
        OffsetDateTime comunicadoEm,
        OffsetDateTime cienciaEm,
        OffsetDateTime revogadoEm,
        String motivoRevogacao,
        Long ocorrenciaOrigemId,
        String notasInternas) {

    public static AdvertenciaResposta de(RegistroDisciplinar r, boolean incluirConfidencialAdmin,
            String notasInternas) {
        return new AdvertenciaResposta(
                r.getId(),
                Resumo.de(r.getUsuario()),
                situacaoDe(r),
                r.getDataOcorrencia(),
                r.getDescricao(),
                r.getTextoFormal(),
                r.getComunicadoEm(),
                r.getCienciaEm(),
                r.getRevogadoEm(),
                r.getMotivoRevogacao(),
                incluirConfidencialAdmin ? r.getOcorrenciaOrigemId() : null,
                incluirConfidencialAdmin ? notasInternas : null);
    }

    public static SituacaoAdvertencia situacaoDe(RegistroDisciplinar r) {
        if (r.getRevogadoEm() != null) {
            return SituacaoAdvertencia.REVOGADA;
        }
        if (r.getCienciaEm() != null) {
            return SituacaoAdvertencia.CIENTE;
        }
        if (r.getComunicadoEm() != null) {
            return SituacaoAdvertencia.COMUNICADA;
        }
        return SituacaoAdvertencia.RASCUNHO_EMITIDA;
    }
}
