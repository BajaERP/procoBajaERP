package com.procobajaerp.backend.pessoas.dto;

import jakarta.validation.constraints.NotBlank;

public record ComunicarAdvertenciaRequisicao(
        @NotBlank(message = "Informe o texto formal que será disponibilizado ao destinatário.") String textoFormal) {
}
