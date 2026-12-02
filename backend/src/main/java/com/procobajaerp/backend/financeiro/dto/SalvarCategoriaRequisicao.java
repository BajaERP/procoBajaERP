package com.procobajaerp.backend.financeiro.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.procobajaerp.backend.financeiro.domain.TipoMovimentacao;

public record SalvarCategoriaRequisicao(
        @NotBlank(message = "Informe o nome da Categoria.") @Size(max = 120) String nome,
        @NotNull(message = "Informe o tipo da Categoria (ENTRADA ou SAIDA).") TipoMovimentacao tipo,
        @Size(max = 2000) String descricao,
        Boolean ativo) {
}
