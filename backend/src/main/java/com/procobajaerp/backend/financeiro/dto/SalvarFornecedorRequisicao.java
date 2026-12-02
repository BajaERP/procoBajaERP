package com.procobajaerp.backend.financeiro.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SalvarFornecedorRequisicao(
        @NotBlank(message = "Informe o nome do Fornecedor.") @Size(max = 180) String nome,
        @Size(max = 20) String documentoFiscal,
        @Size(max = 180) String contato,
        String siteUrl,
        String observacoes,
        Boolean ativo) {
}
