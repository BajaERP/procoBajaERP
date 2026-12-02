package com.procobajaerp.backend.pessoas.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record EmitirAdvertenciaRequisicao(
        @NotNull(message = "Informe o destinatário da Advertência.") @Positive(message = "Integrante inválido.") Long usuarioId,
        @NotNull(message = "Informe a data de referência da ocorrência.") LocalDate dataOcorrencia,
        @NotBlank(message = "Informe o motivo formal da Advertência.") String motivoFormal,
        String notasInternas,
        @Positive(message = "Ocorrência de origem inválida.") Long ocorrenciaOrigemId) {
}
