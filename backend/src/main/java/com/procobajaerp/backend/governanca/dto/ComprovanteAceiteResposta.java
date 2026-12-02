package com.procobajaerp.backend.governanca.dto;

import java.time.OffsetDateTime;

import com.procobajaerp.backend.equipe.dto.Resumo;
import com.procobajaerp.backend.governanca.domain.SituacaoAceitePessoal;
import com.procobajaerp.backend.governanca.domain.SituacaoVigencia;

public record ComprovanteAceiteResposta(
        Resumo usuario,
        Long documentoId,
        String tituloDocumento,
        String tipoDocumento,
        Long versaoId,
        int numeroVersao,
        SituacaoVigencia situacaoVigencia,
        SituacaoAceitePessoal situacaoAceite,
        OffsetDateTime vigenciaInicio,
        OffsetDateTime atribuidaEm,
        OffsetDateTime cienciaEm,
        OffsetDateTime aceiteEm) {
}
