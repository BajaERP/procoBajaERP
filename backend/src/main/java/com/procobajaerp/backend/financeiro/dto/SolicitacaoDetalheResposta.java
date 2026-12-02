package com.procobajaerp.backend.financeiro.dto;

import java.time.OffsetDateTime;
import java.util.List;

import com.procobajaerp.backend.equipe.dto.Resumo;
import com.procobajaerp.backend.financeiro.domain.EscopoCompra;
import com.procobajaerp.backend.financeiro.domain.StatusCompra;

public record SolicitacaoDetalheResposta(
        Long id,
        String titulo,
        String descricao,
        EscopoCompra escopo,
        boolean compartilhada,
        List<SubsistemaFinanceiroResumo> subsistemas,
        EventoResumo evento,
        StatusCompra status,
        int revisaoAtual,
        Resumo solicitante,
        OffsetDateTime criadaEm,
        OffsetDateTime enviadaEm,
        OffsetDateTime atualizadaEm,
        boolean valoresAutorizados,
        String observacoes,
        List<ItemSolicitacaoResposta> itens,
        List<OrcamentoResposta> orcamentos,
        ResumoAprovacaoResposta aprovacao,
        RequisitosEnvioResposta requisitosEnvioPendentes,
        CompraResumoSolicitacaoResposta compra,
        CapacidadesSolicitacaoResposta capacidades) {
}
