package com.procobajaerp.backend.financeiro.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CancelarRegistroFinanceiroRequisicao(
        @NotBlank(message = "Informe o motivo do cancelamento.") @Size(max = 2000) String motivo) {
}
