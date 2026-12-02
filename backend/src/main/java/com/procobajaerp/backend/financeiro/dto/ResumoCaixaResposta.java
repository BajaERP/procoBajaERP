package com.procobajaerp.backend.financeiro.dto;

import java.time.OffsetDateTime;

public record ResumoCaixaResposta(
        long saldoEfetivoCentavos,
        long totalEntradasAtivasCentavos,
        long totalSaidasAtivasCentavos,
        long saldoPrevistoPendenteCentavos,
        long entradasPrevistasPendentesCentavos,
        long saidasPrevistasPendentesCentavos,
        long saldoProjetadoCentavos,
        boolean possuiMovimentacoesAtivas,
        boolean possuiPrevisoesPendentes,
        long comprasAguardandoAprovacao,
        long comprasAprovadasAguardandoPagamento,
        boolean gestorFinanceiroAusente,
        OffsetDateTime calculadoEm) {
}
