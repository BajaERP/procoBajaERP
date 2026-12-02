package com.procobajaerp.backend.documentacao.domain;

/** Estado do fluxo de solicitação e confirmação de exclusão no Drive ({@code status_exclusao_documento}). */
public enum StatusExclusaoDocumento {
    PENDENTE,
    APROVADA,
    REPROVADA,
    EXECUTADA
}
