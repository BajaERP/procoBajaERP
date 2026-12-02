package com.procobajaerp.backend.governanca.dto;

import java.util.List;

public record MinhasPendenciasGovernancaResposta(
        int totalPendentes,
        int totalComCienciaSemAceite,
        List<ItemPendenciaGovernancaResposta> itens) {
}
