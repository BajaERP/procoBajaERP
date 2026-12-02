package com.procobajaerp.backend.financeiro.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record RegistrarReembolsoRequisicao(
        @NotNull(message = "Informe a data do Reembolso.") LocalDate dataMovimentacao,
        @NotNull(message = "Informe o valor do Reembolso em centavos.") @Positive(message = "O valor do Reembolso deve ser maior que zero.") Long valorCentavos,
        @NotNull(message = "Informe a Categoria financeira de Entrada.") Long categoriaId,
        @NotBlank(message = "Informe a descrição do Reembolso.") @Size(max = 2000) String descricao) {
}
