package com.procobajaerp.backend.documentacao.dto;

import java.util.List;

public record BibliotecaDocumentosResposta(
        CapacidadesModuloDocumentosResposta capacidadesModulo,
        List<DocumentoResumoResposta> itens) {
}
