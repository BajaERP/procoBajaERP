package com.procobajaerp.backend.governanca.dto;

import jakarta.validation.constraints.NotBlank;

public record AtualizarRascunhoGovernancaRequisicao(
        @NotBlank(message = "Informe o conteúdo do Rascunho.") String conteudo,
        @NotBlank(message = "Informe o resumo da alteração.") String resumoAlteracao) {
}
