package com.procobajaerp.backend.eventos.dto;

import java.util.List;

public record ReuniaoEventoResposta(
        String pauta,
        String resumo,
        boolean semanal,
        boolean dosGestores,
        List<OpcoesEventosResposta.SubsistemaResumo> subsistemas) {
}
