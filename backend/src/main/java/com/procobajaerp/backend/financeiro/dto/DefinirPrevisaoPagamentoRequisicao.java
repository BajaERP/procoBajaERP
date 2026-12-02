package com.procobajaerp.backend.financeiro.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DefinirPrevisaoPagamentoRequisicao(
        @NotNull(message = "Informe a data prevista de pagamento.") LocalDate dataPrevistaPagamento,
        @NotNull(message = "Informe a Categoria financeira de Saída.") Long categoriaId,
        @Size(max = 2000) String observacoes) {
}
