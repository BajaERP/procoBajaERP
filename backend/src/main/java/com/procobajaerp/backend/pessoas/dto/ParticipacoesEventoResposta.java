package com.procobajaerp.backend.pessoas.dto;

import java.time.OffsetDateTime;
import java.util.List;

public record ParticipacoesEventoResposta(
        EventoResumo evento,
        CapacidadesParticipacaoEvento capacidades,
        List<Long> sugestoesUsuarioIds,
        List<ParticipacaoEventoResposta> participacoes) {

    public record EventoResumo(
            Long id,
            String tipo,
            String nome,
            OffsetDateTime inicioEm,
            boolean cancelado,
            boolean semanal,
            boolean dosGestores) {
    }

    public record CapacidadesParticipacaoEvento(
            boolean podeGerenciarPrevistas,
            boolean podeLancarChamadaFinal,
            boolean podeValidar,
            boolean podeCorrigirValidada) {
    }
}
