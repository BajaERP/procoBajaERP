package com.procobajaerp.backend.financeiro.dto;

import jakarta.validation.constraints.NotBlank;

public record CancelarSolicitacaoRequisicao(
        @NotBlank(message = "Informe o motivo do cancelamento.") String motivo) {
}
