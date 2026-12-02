package com.procobajaerp.backend.eventos.dto;

import java.time.OffsetDateTime;
import java.util.List;

import com.procobajaerp.backend.eventos.domain.SituacaoChamadaEvento;
import com.procobajaerp.backend.eventos.domain.SituacaoEvento;
import com.procobajaerp.backend.eventos.domain.TipoEvento;

public record EventoDetalheResposta(
        Long id,
        TipoEvento tipo,
        SituacaoEvento situacao,
        SituacaoChamadaEvento situacaoChamada,
        String nome,
        String descricao,
        OffsetDateTime inicioEm,
        OffsetDateTime fimEm,
        String localNome,
        String cidade,
        String uf,
        AutorResumo criadoPor,
        OpcoesEventosResposta.UsuarioResumo responsavelPrincipal,
        OffsetDateTime criadoEm,
        CancelamentoEventoResposta cancelamento,
        ReuniaoEventoResposta reuniao,
        CompeticaoEventoResposta competicao,
        List<EventoResponsavelResposta> responsaveis,
        CapacidadesEventoResposta capacidades) {

    public record AutorResumo(Long id, String nome) {
    }

    public record CancelamentoEventoResposta(
            OffsetDateTime canceladoEm,
            AutorResumo canceladoPor,
            String motivo) {
    }
}
