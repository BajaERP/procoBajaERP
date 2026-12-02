package com.procobajaerp.backend.financeiro.domain;

public enum StatusCompra {
    PLANEJADA(2),
    AGUARDANDO_APROVACAO(0),
    APROVADA(3),
    REPROVADA(1),
    REALIZADA_PAGA(4),
    CANCELADA(5);

    private final int ordemOperacional;

    StatusCompra(int ordemOperacional) {
        this.ordemOperacional = ordemOperacional;
    }

    public int ordemOperacional() {
        return ordemOperacional;
    }

    public boolean encerrada() {
        return this == REALIZADA_PAGA || this == CANCELADA;
    }
}
