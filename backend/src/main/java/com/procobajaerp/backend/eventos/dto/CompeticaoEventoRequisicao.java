package com.procobajaerp.backend.eventos.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.Size;

public record CompeticaoEventoRequisicao(
        @Size(max = 100, message = "A edição deve ter no máximo 100 caracteres.") String edicao,
        String desafioTecnico,
        @Size(max = 160, message = "O modelo do veículo deve ter no máximo 160 caracteres.") String modeloVeiculo,
        LocalDate inscricaoInicio,
        LocalDate inscricaoFim,
        String observacoes) {
}
