package com.procobajaerp.backend.pessoas.dto;

import jakarta.validation.constraints.NotBlank;

public record EncerrarOcorrenciaRequisicao(
        @NotBlank(message = "Informe o motivo do encerramento da Ocorrência.") String motivo) {
}
