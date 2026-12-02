package com.procobajaerp.backend.financeiro.dto;

import java.time.LocalDate;
import java.util.List;

public record OrcamentoResposta(
        Long id,
        FornecedorResumo fornecedor,
        String linkOrcamento,
        long valorTotalCentavos,
        String moeda,
        LocalDate dataCotacao,
        String observacoes,
        List<Long> itemIds,
        boolean cobreTodosItens) {
}
