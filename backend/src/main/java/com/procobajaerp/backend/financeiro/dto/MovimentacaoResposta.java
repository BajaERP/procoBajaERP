package com.procobajaerp.backend.financeiro.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;

import com.procobajaerp.backend.equipe.dto.Resumo;
import com.procobajaerp.backend.financeiro.domain.MovimentacaoFinanceira;
import com.procobajaerp.backend.financeiro.domain.OrigemMovimentacao;
import com.procobajaerp.backend.financeiro.domain.SituacaoMovimentacao;
import com.procobajaerp.backend.financeiro.domain.TipoMovimentacao;
import com.procobajaerp.backend.financeiro.domain.ValoresBrl;

public record MovimentacaoResposta(
        Long id,
        TipoMovimentacao tipo,
        OrigemMovimentacao origem,
        SituacaoMovimentacao situacao,
        CategoriaFinanceiraResumo categoria,
        long valorCentavos,
        LocalDate dataMovimentacao,
        String descricao,
        Long compraId,
        Long reembolsoDaCompraId,
        EventoResumo evento,
        Resumo registradoPor,
        OffsetDateTime criadoEm,
        Resumo canceladaPor,
        OffsetDateTime canceladaEm,
        String justificativaCancelamento) {

    public static MovimentacaoResposta de(MovimentacaoFinanceira m) {
        return new MovimentacaoResposta(
                m.getId(),
                m.getTipo(),
                m.getOrigem(),
                m.getSituacao(),
                CategoriaFinanceiraResumo.de(m.getCategoria()),
                ValoresBrl.paraCentavos(m.getValor()),
                m.getDataMovimentacao(),
                m.getDescricao(),
                m.getCompraId(),
                m.getReembolsoDaCompraId(),
                EventoResumo.de(m.getEvento()),
                Resumo.de(m.getRegistradoPor()),
                m.getCriadoEm(),
                m.getCanceladaPor() == null ? null : Resumo.de(m.getCanceladaPor()),
                m.getCanceladaEm(),
                m.getJustificativaCancelamento());
    }
}
