package com.procobajaerp.backend.atividades.dto;

import jakarta.validation.constraints.NotNull;

import com.procobajaerp.backend.atividades.domain.TipoDestinoAlocacao;

public record DestinoAlocacaoRequisicao(
        @NotNull(message = "Informe o tipo de destino (BACKLOG ou SPRINT).")
        TipoDestinoAlocacao tipo,
        Long sprintId) {
}
