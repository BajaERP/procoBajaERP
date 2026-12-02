package com.procobajaerp.backend.financeiro.dto;

import com.procobajaerp.backend.financeiro.domain.CategoriaFinanceira;
import com.procobajaerp.backend.financeiro.domain.TipoMovimentacao;

public record CategoriaFinanceiraDetalheResposta(
        Long id,
        String nome,
        TipoMovimentacao tipo,
        String descricao,
        boolean ativo) {

    public static CategoriaFinanceiraDetalheResposta de(CategoriaFinanceira categoria) {
        return new CategoriaFinanceiraDetalheResposta(
                categoria.getId(),
                categoria.getNome(),
                categoria.getTipo(),
                categoria.getDescricao(),
                categoria.isAtivo());
    }
}
