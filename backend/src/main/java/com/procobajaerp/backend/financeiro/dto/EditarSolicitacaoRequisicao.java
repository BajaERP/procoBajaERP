package com.procobajaerp.backend.financeiro.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.procobajaerp.backend.financeiro.domain.EscopoCompra;

public record EditarSolicitacaoRequisicao(
        @NotBlank(message = "Informe o título da Solicitação.") @Size(max = 180) String titulo,
        String descricao,
        @NotNull(message = "Informe o escopo da Solicitação.") EscopoCompra escopo,
        List<Long> subsistemaIds,
        Long eventoId,
        String observacoes,
        @Valid List<ItemSolicitacaoRequisicao> itens) {
}
