package com.procobajaerp.backend.atividades.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.procobajaerp.backend.atividades.domain.EstadoAtividade;

public record AlterarStatusAtividadeRequisicao(
        @NotNull(message = "Informe o novo estado da Atividade.")
        EstadoAtividade status,
        @Size(max = 2000, message = "A observação deve ter no máximo 2000 caracteres.")
        String observacao) {
}
