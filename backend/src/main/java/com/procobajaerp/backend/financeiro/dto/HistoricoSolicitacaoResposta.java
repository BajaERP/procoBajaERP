package com.procobajaerp.backend.financeiro.dto;

import java.time.OffsetDateTime;
import java.util.List;

import com.procobajaerp.backend.equipe.dto.Resumo;
import com.procobajaerp.backend.financeiro.domain.EscopoCompra;
import com.procobajaerp.backend.financeiro.domain.StatusCompra;

public record HistoricoSolicitacaoResposta(
        Long solicitacaoId,
        boolean valoresAutorizados,
        List<ItemHistoricoStatus> historicoStatus,
        List<ItemHistoricoRevisao> revisoes) {

    public record ItemHistoricoStatus(
            Long id,
            StatusCompra statusAnterior,
            StatusCompra statusNovo,
            String motivo,
            Resumo alteradoPor,
            OffsetDateTime alteradoEm) {
    }

    public record ItemHistoricoRevisao(
            int numeroRevisao,
            String titulo,
            String descricao,
            EscopoCompra escopo,
            boolean compartilhada,
            List<SubsistemaFinanceiroResumo> subsistemas,
            EventoResumo evento,
            OffsetDateTime criadaEm,
            OffsetDateTime enviadaEm,
            String observacoes,
            List<ItemSolicitacaoResposta> itens,
            List<OrcamentoResposta> orcamentos,
            List<DecisaoAprovacaoResposta> decisoes) {
    }
}
