package com.procobajaerp.backend.eventos.dto;

import java.util.List;

import jakarta.validation.constraints.NotNull;

public record DelegarResponsaveisLogisticaRequisicao(
        @NotNull(message = "Informe a lista de responsáveis pela logística.") List<Long> usuarioIds) {
}
