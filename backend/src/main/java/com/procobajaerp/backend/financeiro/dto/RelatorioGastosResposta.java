package com.procobajaerp.backend.financeiro.dto;

import java.time.LocalDate;
import java.util.List;

public record RelatorioGastosResposta(
        LocalDate inicio,
        LocalDate fim,
        long totalEquipeCentavos,
        long gastosGeraisCentavos,
        long totalComprasEquipeCentavos,
        boolean possuiDados,
        List<GastoSubsistemaItem> porSubsistema,
        List<ItemRelatorioGasto> itens) {
}
