package com.procobajaerp.backend.pessoas.domain;

/** Estados do fluxo do Diário de atividades (enum status_diario em V11). */
public enum StatusDiario {
    RASCUNHO,
    AGUARDANDO_VALIDACAO,
    DEVOLVIDO,
    VALIDADO,
    REABERTO
}
