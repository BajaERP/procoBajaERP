package com.procobajaerp.backend.eventos.dto;

import java.time.OffsetDateTime;

public record HistoricoRemarcacaoEventoResposta(
        Long id,
        OffsetDateTime inicioAnterior,
        OffsetDateTime fimAnterior,
        OffsetDateTime inicioNovo,
        OffsetDateTime fimNovo,
        String motivo,
        EventoDetalheResposta.AutorResumo alteradoPor,
        OffsetDateTime alteradoEm) {
}
