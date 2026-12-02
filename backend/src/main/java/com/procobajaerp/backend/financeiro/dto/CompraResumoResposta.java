package com.procobajaerp.backend.financeiro.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import com.procobajaerp.backend.financeiro.domain.EscopoCompra;
import com.procobajaerp.backend.financeiro.domain.StatusCompra;

public record CompraResumoResposta(
        Long id,
        Long solicitacaoId,
        String titulo,
        StatusCompra statusSolicitacao,
        int revisaoAprovada,
        boolean suspensaPorReabertura,
        EscopoCompra escopo,
        boolean compartilhada,
        List<SubsistemaFinanceiroResumo> subsistemas,
        EventoResumo evento,
        FornecedorResumo fornecedorEscolhido,
        long valorAprovadoCentavos,
        Long valorEfetivoPagoCentavos,
        long totalReembolsadoCentavos,
        long custoLiquidoCentavos,
        LocalDate dataPrevistaPagamento,
        OffsetDateTime realizadaEm,
        CapacidadesCompraResposta capacidades) {
}
