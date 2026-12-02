package com.procobajaerp.backend.financeiro.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import com.procobajaerp.backend.financeiro.domain.StatusCompra;

public record CompraDetalheResposta(
        Long id,
        Long solicitacaoId,
        String titulo,
        StatusCompra statusSolicitacao,
        int revisaoAprovada,
        boolean suspensaPorReabertura,
        EventoResumo evento,
        List<SubsistemaFinanceiroResumo> subsistemas,
        boolean compartilhada,
        OrcamentoResposta orcamentoEscolhido,
        LocalDate dataPrevistaPagamento,
        OffsetDateTime realizadaEm,
        String referenciaPagamento,
        String observacoes,
        MovimentacaoResposta pagamentoAtivo,
        PrevisaoVinculadaResumo previsaoVinculada,
        List<MovimentacaoResposta> reembolsos,
        long totalReembolsadoCentavos,
        long saldoReembolsavelCentavos,
        long custoLiquidoCentavos,
        CapacidadesCompraResposta capacidades) {
}
