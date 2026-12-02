package com.procobajaerp.backend.eventos.dto;

import java.util.List;

public record ReuniaoEventoRequisicao(
        String pauta,
        String resumo,
        boolean semanal,
        boolean dosGestores,
        List<Long> subsistemaIds) {
}
