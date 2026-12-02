package com.procobajaerp.backend.financeiro.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import com.procobajaerp.backend.financeiro.domain.EscopoCompra;
import com.procobajaerp.backend.financeiro.domain.OrigemMovimentacao;
import com.procobajaerp.backend.financeiro.domain.SituacaoMovimentacao;
import com.procobajaerp.backend.financeiro.domain.SituacaoPrevisaoFinanceira;
import com.procobajaerp.backend.financeiro.domain.StatusCompra;
import com.procobajaerp.backend.financeiro.domain.TipoMovimentacao;

public record RegistrosFinanceirosEventoResposta(
        EventoResumo evento,
        boolean possuiRegistros,
        TotaisEventoFinanceiroResposta totais,
        List<SolicitacaoEventoResumo> solicitacoes,
        List<CompraEventoResumo> compras,
        List<MovimentacaoEventoResumo> movimentacoes,
        List<PrevisaoEventoResumo> previsoes) {

    public record TotaisEventoFinanceiroResposta(
            long entradasAtivasCentavos,
            long saidasAtivasCentavos,
            long entradasPrevistasPendentesCentavos,
            long saidasPrevistasPendentesCentavos) {
    }

    public record SolicitacaoEventoResumo(
            Long id,
            String titulo,
            StatusCompra status,
            EscopoCompra escopo,
            List<SubsistemaFinanceiroResumo> subsistemas) {
    }

    public record CompraEventoResumo(
            Long id,
            Long solicitacaoId,
            String titulo,
            long valorAprovadoCentavos,
            Long valorEfetivoPagoCentavos,
            OffsetDateTime realizadaEm) {
    }

    public record MovimentacaoEventoResumo(
            Long id,
            TipoMovimentacao tipo,
            OrigemMovimentacao origem,
            SituacaoMovimentacao situacao,
            long valorCentavos,
            LocalDate dataMovimentacao,
            String descricao) {
    }

    public record PrevisaoEventoResumo(
            Long id,
            TipoMovimentacao tipo,
            SituacaoPrevisaoFinanceira situacao,
            Long compraId,
            long valorEstimadoCentavos,
            LocalDate dataPrevista,
            String descricao) {
    }
}
