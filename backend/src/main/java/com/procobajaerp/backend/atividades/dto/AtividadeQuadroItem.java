package com.procobajaerp.backend.atividades.dto;

import java.time.LocalDate;
import java.util.List;

import com.procobajaerp.backend.atividades.domain.DesfechoAlocacao;
import com.procobajaerp.backend.atividades.domain.EstadoAtividade;
import com.procobajaerp.backend.atividades.domain.PrioridadeAtividade;
import com.procobajaerp.backend.atividades.domain.TipoEntradaSprint;

/** Cartão do Quadro: estado de trabalho atual e, à parte, o desfecho da passagem na Sprint exibida. */
public record AtividadeQuadroItem(
        Long id,
        String titulo,
        EstadoAtividade status,
        PrioridadeAtividade prioridade,
        Integer estimativaFibonacci,
        LocalDate prazo,
        boolean compartilhada,
        List<SubsistemaAtividadeResumo> subsistemas,
        List<ResponsavelResumo> responsaveis,
        TipoEntradaSprint origemNaSprint,
        int quantidadeTransferencias,
        DesfechoAlocacao desfechoNaSprint,
        AlertasAtividadeResumo alertas,
        CapacidadesAtividadeResposta capacidades) {
}
