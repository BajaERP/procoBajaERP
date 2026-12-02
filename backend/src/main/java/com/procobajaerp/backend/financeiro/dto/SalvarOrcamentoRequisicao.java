package com.procobajaerp.backend.financeiro.dto;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record SalvarOrcamentoRequisicao(
        @NotNull(message = "Informe o Fornecedor do Orçamento.") Long fornecedorId,
        @NotBlank(message = "Informe o link ou referência do Orçamento.") String linkOrcamento,
        @NotNull(message = "Informe o valor total em centavos.") @PositiveOrZero(message = "O valor total não pode ser negativo.") Long valorTotalCentavos,
        String moeda,
        LocalDate dataCotacao,
        String observacoes,
        @NotEmpty(message = "Informe os itens cobertos pelo Orçamento.") List<Long> itemIds) {
}
