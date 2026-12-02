package com.procobajaerp.backend.governanca.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CriarDocumentoGovernancaRequisicao(
        @NotBlank(message = "Informe o título do Documento.") @Size(max = 200) String titulo,
        @NotBlank(message = "Informe o tipo do Documento.") @Size(max = 100) String tipo,
        String descricao,
        @NotBlank(message = "Informe o conteúdo inicial do Rascunho.") String conteudo,
        String resumoAlteracao) {
}
