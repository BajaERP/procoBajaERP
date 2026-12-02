package com.procobajaerp.backend.financeiro.dto;

import java.time.OffsetDateTime;
import java.util.List;

import com.procobajaerp.backend.equipe.dto.Resumo;
import com.procobajaerp.backend.financeiro.domain.EscopoCompra;
import com.procobajaerp.backend.financeiro.domain.StatusCompra;

public record SolicitacaoResumoResposta(
        Long id,
        String titulo,
        EscopoCompra escopo,
        boolean compartilhada,
        List<SubsistemaFinanceiroResumo> subsistemas,
        EventoResumo evento,
        StatusCompra status,
        int revisaoAtual,
        Resumo solicitante,
        OffsetDateTime criadaEm,
        OffsetDateTime enviadaEm,
        OffsetDateTime atualizadaEm,
        boolean valoresAutorizados,
        int quantidadeItens,
        int orcamentosCount,
        Long valorReferenciaCentavos,
        CapacidadesSolicitacaoResposta capacidades) {
}
