package com.procobajaerp.backend.financeiro.dto;

import java.time.OffsetDateTime;

import com.procobajaerp.backend.equipe.dto.Resumo;
import com.procobajaerp.backend.financeiro.domain.DecisaoAprovacao;
import com.procobajaerp.backend.financeiro.domain.PapelAprovador;

public record DecisaoAprovacaoResposta(
        Long id,
        PapelAprovador papel,
        Resumo aprovador,
        DecisaoAprovacao decisao,
        Long orcamentoId,
        String justificativa,
        OffsetDateTime decididoEm,
        boolean vigente,
        boolean substituidaPorTrocaTitular) {
}
