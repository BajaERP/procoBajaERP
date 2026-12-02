package com.procobajaerp.backend.financeiro.dto;

import java.time.LocalDate;

import com.procobajaerp.backend.financeiro.domain.PrevisaoFinanceira;
import com.procobajaerp.backend.financeiro.domain.SituacaoPrevisaoFinanceira;
import com.procobajaerp.backend.financeiro.domain.TipoMovimentacao;
import com.procobajaerp.backend.financeiro.domain.ValoresBrl;

public record PrevisaoVinculadaResumo(
        Long id,
        SituacaoPrevisaoFinanceira situacao,
        TipoMovimentacao tipo,
        long valorEstimadoCentavos,
        LocalDate dataPrevista,
        Long movimentacaoEfetivaId) {

    public static PrevisaoVinculadaResumo de(PrevisaoFinanceira p) {
        return new PrevisaoVinculadaResumo(
                p.getId(),
                p.getSituacao(),
                p.getTipo(),
                ValoresBrl.paraCentavos(p.getValorEstimado()),
                p.getDataPrevista(),
                p.getMovimentacaoEfetivaId());
    }
}
