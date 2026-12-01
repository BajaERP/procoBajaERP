package com.procobajaerp.backend.atividades.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReabrirAtividadeRequisicao(
        @NotBlank(message = "Informe o motivo da reabertura.")
        @Size(max = 2000, message = "O motivo da reabertura deve ter no máximo 2000 caracteres.")
        String motivo) {
}
