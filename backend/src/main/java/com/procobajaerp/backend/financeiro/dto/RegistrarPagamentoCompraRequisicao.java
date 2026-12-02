package com.procobajaerp.backend.financeiro.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record RegistrarPagamentoCompraRequisicao(
        @NotNull(message = "Informe a data do Pagamento.") LocalDate dataPagamento,
        @NotNull(message = "Informe o valor efetivo pago em centavos.") @Positive(message = "O valor efetivo deve ser maior que zero.") Long valorEfetivoCentavos,
        @NotBlank(message = "Informe a referência do Pagamento (PIX, NF, comprovante).") @Size(max = 255) String referenciaPagamento,
        @NotNull(message = "Informe a Categoria financeira de Saída.") Long categoriaId,
        Long fornecedorId,
        @Size(max = 2000) String observacao) {
}
