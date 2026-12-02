package com.procobajaerp.backend.eventos.dto;

import java.time.OffsetDateTime;

import jakarta.validation.constraints.NotNull;

public record RemarcarEventoRequisicao(
        @NotNull(message = "Informe a nova data e hora de início.") OffsetDateTime inicioEm,
        OffsetDateTime fimEm,
        String motivo) {
}
