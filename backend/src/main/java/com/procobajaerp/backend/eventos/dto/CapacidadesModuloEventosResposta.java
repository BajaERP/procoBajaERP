package com.procobajaerp.backend.eventos.dto;

import java.util.List;

import com.procobajaerp.backend.eventos.domain.TipoEvento;

public record CapacidadesModuloEventosResposta(
        boolean podeCriarQualquerEvento,
        boolean podeCriarReuniaoProprioSubsistema,
        List<TipoEvento> tiposCriaveis) {
}
