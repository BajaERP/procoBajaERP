package com.procobajaerp.backend.financeiro.dto;

import java.time.OffsetDateTime;

import com.procobajaerp.backend.financeiro.domain.EventoFinanceiroRef;
import com.procobajaerp.backend.financeiro.domain.TipoEventoRef;

public record EventoResumo(Long id, String nome, TipoEventoRef tipo, OffsetDateTime inicioEm) {

    public static EventoResumo de(EventoFinanceiroRef evento) {
        return evento == null ? null
                : new EventoResumo(evento.getId(), evento.getNome(), evento.getTipo(), evento.getInicioEm());
    }
}
