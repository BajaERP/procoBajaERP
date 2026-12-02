package com.procobajaerp.backend.eventos.dto;

import java.time.LocalDate;

public record CompeticaoEventoResposta(
        String edicao,
        String desafioTecnico,
        String modeloVeiculo,
        LocalDate inscricaoInicio,
        LocalDate inscricaoFim,
        boolean inscricoesAbertas,
        String observacoes,
        long totalInscricoesAtivas,
        long totalInscricoesConfirmadas) {
}
