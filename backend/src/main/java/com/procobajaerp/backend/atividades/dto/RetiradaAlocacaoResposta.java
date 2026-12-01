package com.procobajaerp.backend.atividades.dto;

import java.time.LocalDate;

import com.procobajaerp.backend.atividades.domain.EstadoAtividade;
import com.procobajaerp.backend.atividades.dto.ResultadoSprintResposta.ItemResultadoRetirada;

public record RetiradaAlocacaoResposta(
        ItemResultadoRetirada alocacaoEncerrada,
        AlocacaoAtualResumo novaAlocacao,
        AtividadeResumoRetirada atividade) {

    public record AtividadeResumoRetirada(
            Long id,
            String titulo,
            EstadoAtividade status,
            LocalDate prazo,
            int quantidadeTransferencias,
            AlocacaoAtualResumo alocacaoAtual) {
    }
}
