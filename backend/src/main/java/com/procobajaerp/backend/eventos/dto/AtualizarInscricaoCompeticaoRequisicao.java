package com.procobajaerp.backend.eventos.dto;

import jakarta.validation.constraints.NotNull;

import com.procobajaerp.backend.eventos.domain.StatusInscricaoCompeticao;

public record AtualizarInscricaoCompeticaoRequisicao(
        @NotNull(message = "Informe o status da inscrição.") StatusInscricaoCompeticao status,
        String observacoes) {
}
