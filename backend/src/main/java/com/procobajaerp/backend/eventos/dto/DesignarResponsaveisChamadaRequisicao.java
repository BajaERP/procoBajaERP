package com.procobajaerp.backend.eventos.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record DesignarResponsaveisChamadaRequisicao(
        List<Long> usuarioIds,
        @Valid List<ItemResponsavelRequisicao> responsaveis) {

    public record ItemResponsavelRequisicao(
            @NotNull(message = "Informe o usuário responsável.") Long usuarioId,
            boolean registraParticipacao,
            boolean gerenciaLogistica) {
    }
}
