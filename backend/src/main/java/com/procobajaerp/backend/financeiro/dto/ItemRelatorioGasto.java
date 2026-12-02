package com.procobajaerp.backend.financeiro.dto;

import java.time.LocalDate;
import java.util.List;

import com.procobajaerp.backend.financeiro.domain.EscopoCompra;
import com.procobajaerp.backend.financeiro.domain.OrigemMovimentacao;

public record ItemRelatorioGasto(
        Long movimentacaoId,
        OrigemMovimentacao origem,
        Long compraId,
        Long solicitacaoId,
        String titulo,
        boolean compartilhada,
        EscopoCompra escopo,
        List<SubsistemaFinanceiroResumo> subsistemas,
        long valorBrutoCentavos,
        long valorReembolsadoCentavos,
        long valorLiquidoCentavos,
        LocalDate dataMovimentacao) {
}
