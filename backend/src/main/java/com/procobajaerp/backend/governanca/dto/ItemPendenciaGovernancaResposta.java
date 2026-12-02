package com.procobajaerp.backend.governanca.dto;

import java.time.OffsetDateTime;

import com.procobajaerp.backend.governanca.domain.SituacaoAceitePessoal;
import com.procobajaerp.backend.governanca.domain.SituacaoVigencia;

public record ItemPendenciaGovernancaResposta(
        Long documentoId,
        String titulo,
        String tipo,
        Long versaoId,
        int numeroVersao,
        SituacaoVigencia situacaoVigencia,
        OffsetDateTime vigenciaInicio,
        OffsetDateTime cienciaEm,
        OffsetDateTime aceiteEm,
        OffsetDateTime atribuidaEm,
        SituacaoAceitePessoal situacaoAceite,
        String referenciaAbertura) {
}
