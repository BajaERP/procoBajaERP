package com.procobajaerp.backend.eventos.dto;

import com.procobajaerp.backend.eventos.domain.StatusInscricaoCompeticao;

public record CriarInscricaoCompeticaoRequisicao(
        Long usuarioId,
        StatusInscricaoCompeticao status,
        String observacoes) {
}
