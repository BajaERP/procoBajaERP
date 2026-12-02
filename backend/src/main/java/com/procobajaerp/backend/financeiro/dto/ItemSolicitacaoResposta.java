package com.procobajaerp.backend.financeiro.dto;

import java.math.BigDecimal;

public record ItemSolicitacaoResposta(
        Long id,
        String descricao,
        BigDecimal quantidade,
        String unidade,
        String linkReferencia,
        Long valorUnitarioEstimadoCentavos,
        String observacoes) {
}
