package com.procobajaerp.backend.atividades.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RetirarAlocacaoRequisicao(
        @NotBlank(message = "Informe o motivo da retirada.")
        @Size(max = 2000, message = "O motivo da retirada deve ter no máximo 2000 caracteres.")
        String motivo,
        @NotNull(message = "Informe o destino da Atividade retirada.")
        @Valid
        DestinoAlocacaoRequisicao destino) {
}
