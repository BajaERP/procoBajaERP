package com.procobajaerp.backend.documentacao.dto;

import java.util.List;

import com.procobajaerp.backend.documentacao.domain.ConfidencialidadeDocumento;

public record OpcoesDocumentosResposta(
        CapacidadesModuloDocumentosResposta capacidadesModulo,
        List<CategoriaDocumentoResposta> categorias,
        List<SubsistemaDocumentoResumo> subsistemasAtivos,
        List<ConfidencialidadeDocumento> classificacoesDisponiveis) {

    public record SubsistemaDocumentoResumo(Long id, String nome, boolean ativo) {
    }
}
