package com.procobajaerp.backend.financeiro.dto;

import java.util.List;

public record RequisitosEnvioResposta(
        boolean prontaParaEnvio,
        int fornecedoresValidos,
        int minimoFornecedores,
        List<Long> itensSemCoberturaCompleta) {
}
