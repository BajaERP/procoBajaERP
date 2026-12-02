package com.procobajaerp.backend.financeiro.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public record CompraResumoSolicitacaoResposta(
        Long id,
        int revisaoAprovada,
        OffsetDateTime realizadaEm,
        LocalDate dataPrevistaPagamento,
        Long valorAprovadoCentavos,
        Long valorEfetivoPagoCentavos,
        String referenciaPagamento,
        OrcamentoResposta orcamentoEscolhido,
        PrevisaoVinculadaResumo previsaoVinculada,
        List<MovimentacaoResposta> reembolsos) {
}
