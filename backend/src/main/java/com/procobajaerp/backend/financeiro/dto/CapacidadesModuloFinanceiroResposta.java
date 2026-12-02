package com.procobajaerp.backend.financeiro.dto;

public record CapacidadesModuloFinanceiroResposta(
        boolean podeSolicitarCompra,
        boolean podeSolicitarEscopoGeralECompartilhado,
        boolean podeAprovarComoCapitao,
        boolean podeAprovarComoFinanceiro,
        boolean podeOperarFinanceiro,
        boolean podeConsultarSaldoERelatorios,
        boolean podeGerenciarFornecedores) {
}
