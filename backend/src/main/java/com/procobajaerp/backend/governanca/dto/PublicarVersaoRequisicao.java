package com.procobajaerp.backend.governanca.dto;

import java.time.OffsetDateTime;

public record PublicarVersaoRequisicao(
        OffsetDateTime vigenciaInicio,
        String revisaoEsperada) {
}
