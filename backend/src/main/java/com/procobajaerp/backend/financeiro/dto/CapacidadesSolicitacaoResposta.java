package com.procobajaerp.backend.financeiro.dto;

public record CapacidadesSolicitacaoResposta(
        boolean podeEditarPlanejamento,
        boolean podeGerenciarOrcamentos,
        boolean podeEnviarParaAprovacao,
        boolean podeRetirarDaAnalise,
        boolean podePrepararNovaRevisao,
        boolean podeAprovarOuReprovar,
        boolean podeCancelar,
        boolean podeRegistrarPagamento,
        boolean podeCorrigirPagamento,
        boolean podeRegistrarReembolso) {
}
