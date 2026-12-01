package com.procobajaerp.backend.atividades.dto;

import com.procobajaerp.backend.atividades.domain.TipoAlertaAtividade;

public record AlertasAtividadeResumo(boolean poucoProgresso, boolean atrasada, boolean transferida,
        boolean semResponsavelAtivo) {

    public static final AlertasAtividadeResumo NENHUM = new AlertasAtividadeResumo(false, false, false, false);

    public boolean possui(TipoAlertaAtividade tipo) {
        return switch (tipo) {
            case POUCO_PROGRESSO -> poucoProgresso;
            case ATRASADA -> atrasada;
            case TRANSFERIDA -> transferida;
            case SEM_RESPONSAVEL_ATIVO -> semResponsavelAtivo;
        };
    }
}
