package com.procobajaerp.backend.documentacao.dto;

public record CapacidadesDocumentoResposta(
        boolean podeEditarMetadados,
        boolean podeReclassificar,
        boolean podePublicarVersao,
        boolean podeSolicitarExclusao,
        boolean podeDecidirExclusao,
        boolean podeRestaurar) {
}
