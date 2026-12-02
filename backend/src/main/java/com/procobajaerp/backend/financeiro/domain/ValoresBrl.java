package com.procobajaerp.backend.financeiro.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.Map;

import com.procobajaerp.backend.shared.RegraDeNegocioException;

/**
 * Conversão exata entre centavos inteiros da API e {@code numeric(14,2)}/{@code numeric(12,3)} em BRL.
 */
public final class ValoresBrl {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");

    private ValoresBrl() {
    }

    public static BigDecimal deCentavos(long centavos) {
        return BigDecimal.valueOf(centavos, 2);
    }

    public static BigDecimal deCentavosOuNulo(Long centavos) {
        return centavos == null ? null : deCentavos(centavos);
    }

    public static Long paraCentavos(BigDecimal valor) {
        if (valor == null) {
            return null;
        }
        return valor.setScale(2, RoundingMode.UNNECESSARY).movePointRight(2).longValueExact();
    }

    /** Valida quantidade positiva com até 3 casas decimais e normaliza para {@code numeric(12,3)}. */
    public static BigDecimal normalizarQuantidade(BigDecimal quantidade) {
        if (quantidade == null || quantidade.compareTo(BigDecimal.ZERO) <= 0) {
            throw new RegraDeNegocioException(
                    "A quantidade do item deve ser maior que zero.",
                    Map.of("erros", Map.of("quantidade", "Informe uma quantidade positiva.")));
        }
        BigDecimal limpa = quantidade.stripTrailingZeros();
        if (limpa.scale() > 3) {
            throw new RegraDeNegocioException(
                    "A quantidade do item aceita no máximo 3 casas decimais.",
                    Map.of("erros", Map.of("quantidade", "Use no máximo 3 casas decimais.")));
        }
        return limpa.setScale(3, RoundingMode.UNNECESSARY);
    }

    public static String validarMoedaBrl(String moeda) {
        if (moeda == null || moeda.isBlank()) {
            return "BRL";
        }
        String normalizada = moeda.strip().toUpperCase(Locale.ROOT);
        if (!"BRL".equals(normalizada)) {
            throw new RegraDeNegocioException(
                    "Os Orçamentos da primeira entrega aceitam exclusivamente a moeda BRL.",
                    Map.of("codigo", "MOEDA_NAO_SUPORTADA", "erros", Map.of("moeda", "Informe BRL.")));
        }
        return "BRL";
    }

    public static String formatarBrl(long centavos) {
        NumberFormat fmt = NumberFormat.getCurrencyInstance(PT_BR);
        return fmt.format(deCentavos(centavos));
    }
}
