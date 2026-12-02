package com.procobajaerp.backend.documentacao.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SalvarCategoriaDocumentoRequisicao(
        @NotBlank(message = "Informe o nome da categoria.")
        @Size(max = 120, message = "O nome da categoria deve ter no máximo 120 caracteres.") String nome,
        String descricao) {
}
