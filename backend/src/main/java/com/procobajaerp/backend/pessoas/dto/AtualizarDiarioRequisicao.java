package com.procobajaerp.backend.pessoas.dto;

import jakarta.validation.constraints.NotBlank;

public record AtualizarDiarioRequisicao(
        @NotBlank(message = "Descreva as atividades realizadas.") String descricao) {
}
