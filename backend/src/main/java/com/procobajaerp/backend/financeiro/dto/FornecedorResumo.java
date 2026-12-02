package com.procobajaerp.backend.financeiro.dto;

import com.procobajaerp.backend.financeiro.domain.Fornecedor;

public record FornecedorResumo(Long id, String nome, boolean ativo) {

    public static FornecedorResumo de(Fornecedor fornecedor) {
        return new FornecedorResumo(fornecedor.getId(), fornecedor.getNome(), fornecedor.isAtivo());
    }
}
