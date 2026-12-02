package com.procobajaerp.backend.pessoas.dto;

import jakarta.validation.constraints.NotBlank;

public record AtualizarObservacaoRequisicao(
        @NotBlank(message = "Informe a nova descrição da observação.") String descricao,
        @NotBlank(message = "Informe o motivo da correção.") String motivo) {
}
