package com.procobajaerp.backend.pessoas.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.procobajaerp.backend.equipe.dto.Resumo;

public record IndicadoresPresencaResposta(
        LocalDate inicio,
        LocalDate fim,
        IndicadorAgregado resumoEquipe,
        List<IndicadorSubsistema> porSubsistema,
        List<IndicadorIntegrante> porIntegrante) {

    public record IndicadorAgregado(
            long totalRegistrosValidados,
            long presentesValidadas,
            long ausentesValidadas,
            long justificadasValidadas,
            long elegiveisFrequencia,
            boolean possuiDadosElegiveis,
            BigDecimal frequenciaPercentual,
            String mensagemFrequencia,
            long totalMinutosValidados,
            long presentesSemHorarioValidadas) {
    }

    public record IndicadorSubsistema(
            Resumo subsistema,
            boolean ativo,
            IndicadorAgregado indicador) {
    }

    public record IndicadorIntegrante(
            Resumo usuario,
            Resumo subsistema,
            IndicadorAgregado indicador) {
    }
}
