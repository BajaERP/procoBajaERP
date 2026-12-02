package com.procobajaerp.backend.pessoas.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import com.procobajaerp.backend.pessoas.domain.SituacaoParticipacao;

public record RegistrarChamadaEventoRequisicao(
        @NotEmpty(message = "Informe ao menos um participante na chamada.") List<@Valid ItemChamadaEventoRequisicao> itens) {

    public record ItemChamadaEventoRequisicao(
            @NotNull(message = "Informe o participante.") @Positive(message = "Integrante inválido.") Long usuarioId,
            @NotNull(message = "Informe a situação da participação.") SituacaoParticipacao situacao,
            String justificativa) {
    }
}
