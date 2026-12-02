package com.procobajaerp.backend.financeiro.dto;

public record GastoSubsistemaItem(
        SubsistemaFinanceiroResumo subsistema,
        long totalCentavos,
        long quantidadeCompras,
        boolean contemCompartilhadas) {
}
