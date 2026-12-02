package com.procobajaerp.backend.financeiro.dto;

import com.procobajaerp.backend.financeiro.domain.CategoriaFinanceira;
import com.procobajaerp.backend.financeiro.domain.TipoMovimentacao;

public record CategoriaFinanceiraResumo(Long id, String nome, TipoMovimentacao tipo, boolean ativo) {

    public static CategoriaFinanceiraResumo de(CategoriaFinanceira categoria) {
        return new CategoriaFinanceiraResumo(categoria.getId(), categoria.getNome(), categoria.getTipo(),
                categoria.isAtivo());
    }
}
