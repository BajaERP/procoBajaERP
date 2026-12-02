package com.procobajaerp.backend.eventos.dto;

import java.math.BigDecimal;

public record ResultadoCompeticaoResposta(
        Long id,
        Long competicaoEventoId,
        String modalidade,
        Integer posicao,
        BigDecimal pontuacao,
        String descricao) {
}
