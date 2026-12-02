package com.procobajaerp.backend.pessoas.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CriarDiarioRequisicao(
        @NotNull(message = "Informe a data da atividade.") LocalDate dataAtividade,
        @NotBlank(message = "Descreva as atividades realizadas.") String descricao) {
}
