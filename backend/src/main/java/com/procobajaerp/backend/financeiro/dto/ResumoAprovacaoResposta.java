package com.procobajaerp.backend.financeiro.dto;

import java.util.List;

public record ResumoAprovacaoResposta(
        boolean gestorFinanceiroAusente,
        Boolean divergenciaOrcamento,
        boolean pendenteCapitao,
        boolean pendenteFinanceiro,
        List<DecisaoAprovacaoResposta> decisoes) {
}
