package com.procobajaerp.backend.financeiro.dto;

import java.util.List;

import com.procobajaerp.backend.equipe.dto.Resumo;

public record OpcoesFinanceiroResposta(
        CapacidadesModuloFinanceiroResposta capacidades,
        List<SubsistemaFinanceiroResumo> subsistemasCriacao,
        List<SubsistemaFinanceiroResumo> subsistemasFiltro,
        List<CategoriaFinanceiraResumo> categoriasEntrada,
        List<CategoriaFinanceiraResumo> categoriasSaida,
        List<FornecedorResumo> fornecedoresAtivos,
        Resumo gestorFinanceiroAtual,
        boolean gestorFinanceiroAusente) {
}
