package com.procobajaerp.backend.pessoas.dto;

import java.time.LocalDate;
import java.time.LocalTime;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.procobajaerp.backend.pessoas.domain.SituacaoPresenca;

public record EditarPresencaRequisicao(
        @NotNull(message = "Informe a situação da presença.") SituacaoPresenca situacao,
        LocalTime horaInicio,
        LocalTime horaFim,
        LocalDate dataSaida,
        @Size(max = 2000) String justificativa,
        @Size(max = 2000) String observacoes,
        @Size(max = 2000) String motivo) {
}
