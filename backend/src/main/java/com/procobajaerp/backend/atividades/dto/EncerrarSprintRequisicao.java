package com.procobajaerp.backend.atividades.dto;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record EncerrarSprintRequisicao(
        Boolean confirmacao,
        List<@NotNull(message = "Informe um item de pendência válido.") @Valid DestinoPendenciaRequisicao> destinosPendencias) {

    public record DestinoPendenciaRequisicao(
            @NotNull(message = "Informe o identificador da Atividade pendente.")
            Long atividadeId,
            @NotNull(message = "Informe o destino da pendência.")
            @Valid
            DestinoAlocacaoRequisicao destino,
            LocalDate novoPrazo) {
    }
}
