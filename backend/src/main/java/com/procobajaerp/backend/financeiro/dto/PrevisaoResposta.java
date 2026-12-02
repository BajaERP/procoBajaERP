package com.procobajaerp.backend.financeiro.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;

import com.procobajaerp.backend.equipe.dto.Resumo;
import com.procobajaerp.backend.financeiro.domain.PrevisaoFinanceira;
import com.procobajaerp.backend.financeiro.domain.SituacaoPrevisaoFinanceira;
import com.procobajaerp.backend.financeiro.domain.TipoMovimentacao;
import com.procobajaerp.backend.financeiro.domain.ValoresBrl;

public record PrevisaoResposta(
        Long id,
        TipoMovimentacao tipo,
        SituacaoPrevisaoFinanceira situacao,
        CategoriaFinanceiraResumo categoria,
        long valorEstimadoCentavos,
        LocalDate dataPrevista,
        String descricao,
        Long solicitacaoId,
        Long compraId,
        Long movimentacaoEfetivaId,
        MovimentacaoResposta movimentacaoEfetiva,
        EventoResumo evento,
        Resumo criadaPor,
        Resumo canceladaPor,
        OffsetDateTime canceladaEm,
        String motivoCancelamento,
        OffsetDateTime atualizadaEm) {

    public static PrevisaoResposta de(PrevisaoFinanceira p, MovimentacaoResposta movimentacaoEfetiva) {
        return new PrevisaoResposta(
                p.getId(),
                p.getTipo(),
                p.getSituacao(),
                CategoriaFinanceiraResumo.de(p.getCategoria()),
                ValoresBrl.paraCentavos(p.getValorEstimado()),
                p.getDataPrevista(),
                p.getDescricao(),
                p.getSolicitacaoId(),
                p.getCompraId(),
                p.getMovimentacaoEfetivaId(),
                movimentacaoEfetiva,
                EventoResumo.de(p.getEvento()),
                Resumo.de(p.getCriadaPor()),
                p.getCanceladaPor() == null ? null : Resumo.de(p.getCanceladaPor()),
                p.getCanceladaEm(),
                p.getMotivoCancelamento(),
                p.getAtualizadaEm());
    }
}
