package com.procobajaerp.backend.pessoas.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CriarRegistroDisciplinarRequisicao(
        @NotNull(message = "Informe o integrante.") @Positive(message = "Integrante inválido.") Long usuarioId,
        @NotNull(message = "Informe a data da ocorrência.") LocalDate dataOcorrencia,
        @NotBlank(message = "Informe a descrição do registro.") String descricao) {
}
