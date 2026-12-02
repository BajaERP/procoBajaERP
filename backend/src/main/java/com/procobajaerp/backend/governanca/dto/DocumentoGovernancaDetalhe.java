package com.procobajaerp.backend.governanca.dto;

import java.time.OffsetDateTime;
import java.util.List;

import com.procobajaerp.backend.equipe.dto.Resumo;

public record DocumentoGovernancaDetalhe(
        Long id,
        String titulo,
        String tipo,
        String descricao,
        boolean ativo,
        Resumo criadoPor,
        OffsetDateTime criadoEm,
        int totalVersoesVisiveis,
        VersaoGovernancaDetalhe versaoVigenteAtual,
        VersaoGovernancaDetalhe versaoFuturaAtual,
        List<VersaoGovernancaDetalhe> versoes) {
}
