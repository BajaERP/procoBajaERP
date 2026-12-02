package com.procobajaerp.backend.governanca.dto;

import java.time.OffsetDateTime;

import com.procobajaerp.backend.governanca.domain.SituacaoVigencia;

public record DocumentoGovernancaResumo(
        Long id,
        String titulo,
        String tipo,
        String descricao,
        boolean ativo,
        int totalVersoesVisiveis,
        Long versaoVigenteId,
        Integer numeroVersaoVigente,
        OffsetDateTime vigenciaInicioVigente,
        Long versaoFuturaId,
        Integer numeroVersaoFutura,
        OffsetDateTime vigenciaInicioFutura,
        boolean possuiRascunhoVisivel,
        SituacaoVigencia situacaoPrincipal) {
}
