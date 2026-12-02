package com.procobajaerp.backend.governanca.dto;

import java.time.OffsetDateTime;
import java.util.List;

import com.procobajaerp.backend.equipe.dto.Resumo;
import com.procobajaerp.backend.governanca.domain.SituacaoVigencia;
import com.procobajaerp.backend.governanca.domain.StatusVersaoGovernanca;

public record VersaoGovernancaDetalhe(
        Long id,
        Long documentoId,
        String tituloDocumento,
        String tipoDocumento,
        int numeroVersao,
        String conteudo,
        StatusVersaoGovernanca status,
        SituacaoVigencia situacaoVigencia,
        Resumo criadaPor,
        OffsetDateTime criadaEm,
        OffsetDateTime prontaEm,
        Resumo prontaPor,
        Resumo aprovadaPor,
        OffsetDateTime aprovadaEm,
        OffsetDateTime publicadaEm,
        OffsetDateTime vigenciaInicio,
        OffsetDateTime vigenciaFim,
        Resumo fimPor,
        String motivoFim,
        String revisaoHash,
        List<ItemHistoricoEdicaoResposta> historicoEdicoes) {
}
