package com.procobajaerp.backend.eventos.dto;

import java.time.OffsetDateTime;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.procobajaerp.backend.eventos.domain.TipoEvento;

public record SalvarEventoRequisicao(
        @NotNull(message = "Informe o tipo do evento.") TipoEvento tipo,
        @NotBlank(message = "Informe o nome do evento.") @Size(max = 200, message = "O nome deve ter no máximo 200 caracteres.") String nome,
        String descricao,
        @NotNull(message = "Informe a data e hora de início do evento.") OffsetDateTime inicioEm,
        OffsetDateTime fimEm,
        @Size(max = 180, message = "O nome do local deve ter no máximo 180 caracteres.") String localNome,
        @Size(max = 120, message = "A cidade deve ter no máximo 120 caracteres.") String cidade,
        @Size(max = 2, message = "A UF deve ter exatamente 2 letras.") String uf,
        Long responsavelPrincipalUsuarioId,
        @Valid ReuniaoEventoRequisicao reuniao,
        @Valid CompeticaoEventoRequisicao competicao) {
}
