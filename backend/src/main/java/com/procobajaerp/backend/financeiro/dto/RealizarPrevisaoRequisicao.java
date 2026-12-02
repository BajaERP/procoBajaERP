package com.procobajaerp.backend.financeiro.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record RealizarPrevisaoRequisicao(
        @NotNull(message = "Informe o valor efetivo em centavos.") @Positive(message = "O valor efetivo deve ser maior que zero.") Long valorEfetivoCentavos,
        @NotNull(message = "Informe a data da Movimentação.") LocalDate dataMovimentacao,
        @Size(max = 2000) String descricao) {
}
