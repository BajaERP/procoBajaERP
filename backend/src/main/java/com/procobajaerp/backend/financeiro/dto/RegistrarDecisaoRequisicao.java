package com.procobajaerp.backend.financeiro.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.procobajaerp.backend.financeiro.domain.DecisaoAprovacao;

public record RegistrarDecisaoRequisicao(
        @NotNull(message = "Informe a decisão (APROVADA ou REPROVADA).") DecisaoAprovacao decisao,
        Long orcamentoId,
        @Size(max = 2000) String justificativa) {
}
