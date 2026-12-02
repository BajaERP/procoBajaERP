package com.procobajaerp.backend.pessoas.dto;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ValidarPresencasRequisicao(
        @NotEmpty(message = "Selecione pelo menos um registro de presença para validar.") List<@NotNull Long> ids,
        @Size(max = 2000) String observacao) {
}
