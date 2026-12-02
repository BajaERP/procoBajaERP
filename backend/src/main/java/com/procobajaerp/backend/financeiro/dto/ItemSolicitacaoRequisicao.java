package com.procobajaerp.backend.financeiro.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record ItemSolicitacaoRequisicao(
        Long id,
        @NotBlank(message = "Informe a descrição do item.") @Size(max = 255) String descricao,
        @NotNull(message = "Informe a quantidade do item.") @Positive(message = "A quantidade deve ser maior que zero.") BigDecimal quantidade,
        @Size(max = 30) String unidade,
        String linkReferencia,
        @PositiveOrZero(message = "O valor unitário estimado não pode ser negativo.") Long valorUnitarioEstimadoCentavos,
        String observacoes) {
}
