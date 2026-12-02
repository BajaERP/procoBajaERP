package com.procobajaerp.backend.documentacao.dto;

import java.util.List;

import com.procobajaerp.backend.documentacao.domain.ConfidencialidadeDocumento;

public record CapacidadesModuloDocumentosResposta(
        boolean podeGerenciarCategorias,
        boolean podeImportarDoDrive,
        boolean podeEnviarComumRestrito,
        boolean podeEnviarAdminConfidencial,
        boolean podeEnviarFinanceiroConfidencial,
        boolean podeVerLixeira,
        List<ConfidencialidadeDocumento> classificacoesDisponiveisParaEnvio) {
}
