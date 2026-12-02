package com.procobajaerp.backend.financeiro.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import com.procobajaerp.backend.financeiro.domain.TipoMovimentacao;

public record CriarPrevisaoRequisicao(
        @NotNull(message = "Informe o tipo da Previsão.") TipoMovimentacao tipo,
        @NotNull(message = "Informe a Categoria financeira.") Long categoriaId,
        @NotNull(message = "Informe o valor estimado em centavos.") @PositiveOrZero(message = "O valor estimado não pode ser negativo.") Long valorEstimadoCentavos,
        @NotNull(message = "Informe a data prevista.") LocalDate dataPrevista,
        @NotBlank(message = "Informe a descrição da Previsão.") @Size(max = 255) String descricao,
        Long solicitacaoId,
        Long eventoId) {
}
