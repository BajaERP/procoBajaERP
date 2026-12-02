package com.procobajaerp.backend.governanca.dto;

import java.time.OffsetDateTime;
import java.util.List;

import com.procobajaerp.backend.equipe.dto.Resumo;
import com.procobajaerp.backend.governanca.domain.SituacaoAceitePessoal;
import com.procobajaerp.backend.governanca.domain.SituacaoVigencia;

public record AcompanhamentoVersaoResposta(
        Long versaoId,
        int numeroVersao,
        Long documentoId,
        String tituloDocumento,
        SituacaoVigencia situacaoVigencia,
        OffsetDateTime vigenciaInicio,
        OffsetDateTime vigenciaFim,
        String motivoFim,
        TotaisAcompanhamento totais,
        List<ItemAcompanhamentoIntegrante> integrantesAtivos,
        List<ItemAcompanhamentoIntegrante> historicoContasInativas) {

    public record TotaisAcompanhamento(
            int elegiveisAtivos,
            int cienciaRegistrada,
            int aceitesConcluidos,
            int cientesSemAceite,
            int pendentes) {
    }

    public record ItemAcompanhamentoIntegrante(
            Resumo usuario,
            String perfil,
            boolean ativoNaEquipe,
            SituacaoAceitePessoal situacaoAceite,
            OffsetDateTime atribuidaEm,
            OffsetDateTime cienciaEm,
            OffsetDateTime aceiteEm) {
    }
}
