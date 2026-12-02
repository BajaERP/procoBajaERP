package com.procobajaerp.backend.financeiro.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import com.procobajaerp.backend.financeiro.domain.TipoMovimentacao;

public record CriarMovimentacaoRequisicao(
        @NotNull(message = "Informe o tipo da Movimentação.") TipoMovimentacao tipo,
        @NotNull(message = "Informe a Categoria financeira.") Long categoriaId,
        @NotNull(message = "Informe o valor em centavos.") @Positive(message = "O valor deve ser maior que zero.") Long valorCentavos,
        @NotNull(message = "Informe a data da Movimentação.") LocalDate dataMovimentacao,
        @NotBlank(message = "Informe a descrição da Movimentação.") @Size(max = 2000) String descricao,
        Long eventoId) {
}
