package com.procobajaerp.backend.financeiro.dto;

import com.procobajaerp.backend.financeiro.domain.Fornecedor;

public record FornecedorDetalheResposta(
        Long id,
        String nome,
        String documentoFiscal,
        String contato,
        String siteUrl,
        String observacoes,
        boolean ativo) {

    public static FornecedorDetalheResposta de(Fornecedor fornecedor, boolean dadosRestritosAutorizados) {
        return new FornecedorDetalheResposta(
                fornecedor.getId(),
                fornecedor.getNome(),
                dadosRestritosAutorizados ? fornecedor.getDocumentoFiscal() : null,
                dadosRestritosAutorizados ? fornecedor.getContato() : null,
                fornecedor.getSiteUrl(),
                dadosRestritosAutorizados ? fornecedor.getObservacoes() : null,
                fornecedor.isAtivo());
    }
}
