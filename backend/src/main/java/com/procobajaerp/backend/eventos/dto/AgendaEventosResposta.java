package com.procobajaerp.backend.eventos.dto;

import java.time.OffsetDateTime;
import java.util.List;

public record AgendaEventosResposta(
        CapacidadesModuloEventosResposta capacidadesModulo,
        List<EventoResumoResposta> itens) {
}
