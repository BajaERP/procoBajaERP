package com.procobajaerp.backend.eventos.dto;

import java.time.OffsetDateTime;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.procobajaerp.backend.eventos.domain.TipoLogistica;

public record SalvarLogisticaEventoRequisicao(
        @NotNull(message = "Informe o tipo de logística.") TipoLogistica tipo,
        String descricao,
        @Size(max = 255, message = "O local de referência deve ter no máximo 255 caracteres.") String localReferencia,
        OffsetDateTime inicioEm,
        OffsetDateTime fimEm,
        Boolean transporteCompartilhado,
        @Size(max = 160, message = "O nome da equipe parceira deve ter no máximo 160 caracteres.") String equipeParceira,
        boolean auxilioRecebido,
        @Size(max = 160, message = "A instituição concedente deve ter no máximo 160 caracteres.") String instituicaoAuxilio,
        String descricaoAuxilio,
        String observacoes) {
}
