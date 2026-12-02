package com.procobajaerp.backend.eventos.dto;

import java.time.OffsetDateTime;
import java.util.List;

import com.procobajaerp.backend.eventos.domain.SituacaoChamadaEvento;
import com.procobajaerp.backend.eventos.domain.SituacaoEvento;
import com.procobajaerp.backend.eventos.domain.TipoEvento;

public record EventoResumoResposta(
        Long id,
        TipoEvento tipo,
        SituacaoEvento situacao,
        SituacaoChamadaEvento situacaoChamada,
        String nome,
        OffsetDateTime inicioEm,
        OffsetDateTime fimEm,
        String localNome,
        String cidade,
        String uf,
        OpcoesEventosResposta.UsuarioResumo responsavelPrincipal,
        boolean semanal,
        boolean dosGestores,
        List<OpcoesEventosResposta.SubsistemaResumo> subsistemas,
        CapacidadesEventoResposta capacidades,
        String referenciaAbertura) {
}
