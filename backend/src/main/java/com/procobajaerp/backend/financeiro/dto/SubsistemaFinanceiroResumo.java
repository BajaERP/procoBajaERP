package com.procobajaerp.backend.financeiro.dto;

import com.procobajaerp.backend.equipe.domain.Subsistema;

public record SubsistemaFinanceiroResumo(Long id, String nome, boolean ativo) {

    public static SubsistemaFinanceiroResumo de(Subsistema subsistema) {
        return new SubsistemaFinanceiroResumo(subsistema.getId(), subsistema.getNome(), subsistema.isAtivo());
    }
}
