package com.procobajaerp.backend.financeiro.dto;

public record CapacidadesCompraResposta(
        boolean podeDefinirPrevisao,
        boolean podeCancelarCompra,
        boolean podeRegistrarPagamento,
        boolean podeCorrigirPagamento,
        boolean podeRegistrarReembolso) {
}
