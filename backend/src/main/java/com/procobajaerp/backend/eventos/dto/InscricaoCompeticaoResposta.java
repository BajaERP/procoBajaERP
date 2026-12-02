package com.procobajaerp.backend.eventos.dto;

import java.time.LocalDate;

import com.procobajaerp.backend.eventos.domain.StatusInscricaoCompeticao;

public record InscricaoCompeticaoResposta(
        Long id,
        Long competicaoEventoId,
        OpcoesEventosResposta.UsuarioResumo usuario,
        StatusInscricaoCompeticao status,
        LocalDate dataInscricao,
        String observacoes) {
}
