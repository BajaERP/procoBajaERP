package com.procobajaerp.backend.eventos.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SalvarResultadoCompeticaoRequisicao(
        @NotBlank(message = "Informe a modalidade avaliada.")
        @Size(max = 140, message = "A modalidade deve ter no máximo 140 caracteres.") String modalidade,
        Integer posicao,
        BigDecimal pontuacao,
        String descricao) {
}
