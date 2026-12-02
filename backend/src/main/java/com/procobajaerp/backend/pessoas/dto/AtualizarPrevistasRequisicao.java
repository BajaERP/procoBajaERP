package com.procobajaerp.backend.pessoas.dto;

import java.util.List;

import jakarta.validation.constraints.Positive;

public record AtualizarPrevistasRequisicao(
        Boolean usarSugestao,
        List<@Positive(message = "Integrante inválido.") Long> usuarioIds) {
}
