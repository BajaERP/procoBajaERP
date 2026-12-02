package com.procobajaerp.backend.eventos.dto;

import jakarta.validation.constraints.NotBlank;

public record CancelarEventoRequisicao(
        @NotBlank(message = "Informe o motivo do cancelamento.") String motivo) {
}
