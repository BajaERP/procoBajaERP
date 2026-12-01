package com.procobajaerp.backend.atividades.dto;

import java.util.ArrayList;
import java.util.List;

import com.procobajaerp.backend.atividades.domain.AlocacaoSprint;

/** Resposta de {@code GET /api/atividades/quadro}. */
public record QuadroAtividadesResposta(
        SprintResumoDetalhadoResposta sprint,
        List<SprintResumo> sprintsSelecionaveis,
        CapacidadesModuloResposta capacidades,
        ResumoQuadro resumo,
        ColunasQuadro colunas) {

    public static QuadroAtividadesResposta semSprint(List<SprintResumo> sprintsSelecionaveis,
            CapacidadesModuloResposta capacidades) {
        return new QuadroAtividadesResposta(null, sprintsSelecionaveis, capacidades, ResumoQuadro.de(List.of()),
                ColunasQuadro.de(List.of()));
    }

    /** Contagens sobre os cartões exibidos, depois do escopo e dos filtros. */
    public record ResumoQuadro(
            int total,
            int naoIniciadas,
            int emAndamento,
            int pausadas,
            int concluidas,
            int poucoProgresso,
            int atrasadas,
            int transferidas,
            int semResponsavelAtivo,
            int concluidasNoEncerramento,
            int naoConcluidasNoEncerramento,
            int retiradas) {

        public static ResumoQuadro de(List<AtividadeQuadroItem> itens) {
            return de(itens, List.of());
        }

        public static ResumoQuadro de(List<AtividadeQuadroItem> itens, List<AlocacaoSprint> passagensContabilizadas) {
            int naoIniciadas = 0, emAndamento = 0, pausadas = 0, concluidas = 0;
            int poucoProgresso = 0, atrasadas = 0, transferidas = 0, semResponsavel = 0;
            int concluidasNoEncerramento = 0, naoConcluidasNoEncerramento = 0, retiradas = 0;
            for (AtividadeQuadroItem item : itens) {
                switch (item.status()) {
                    case NAO_INICIADA -> naoIniciadas++;
                    case EM_ANDAMENTO -> emAndamento++;
                    case PAUSADA -> pausadas++;
                    case CONCLUIDA -> concluidas++;
                    case NAO_CONCLUIDA -> {
                        // Não é estado de trabalho; nunca é o status atual de uma Atividade.
                    }
                }
                AlertasAtividadeResumo alertas = item.alertas();
                poucoProgresso += alertas.poucoProgresso() ? 1 : 0;
                atrasadas += alertas.atrasada() ? 1 : 0;
                transferidas += alertas.transferida() ? 1 : 0;
                semResponsavel += alertas.semResponsavelAtivo() ? 1 : 0;
            }
            for (AlocacaoSprint passagem : passagensContabilizadas) {
                switch (passagem.getDesfecho()) {
                    case CONCLUIDA -> concluidasNoEncerramento++;
                    case NAO_CONCLUIDA -> naoConcluidasNoEncerramento++;
                    case RETIRADA -> retiradas++;
                    case ALOCADA -> {
                        // Passagem ainda aberta.
                    }
                }
            }
            return new ResumoQuadro(itens.size(), naoIniciadas, emAndamento, pausadas, concluidas, poucoProgresso,
                    atrasadas, transferidas, semResponsavel, concluidasNoEncerramento, naoConcluidasNoEncerramento,
                    retiradas);
        }
    }

    /** Cartões agrupados pelo estado de trabalho atual, na ordem recebida. */
    public record ColunasQuadro(
            List<AtividadeQuadroItem> naoIniciada,
            List<AtividadeQuadroItem> emAndamento,
            List<AtividadeQuadroItem> pausada,
            List<AtividadeQuadroItem> concluida) {

        public static ColunasQuadro de(List<AtividadeQuadroItem> itens) {
            List<AtividadeQuadroItem> naoIniciada = new ArrayList<>();
            List<AtividadeQuadroItem> emAndamento = new ArrayList<>();
            List<AtividadeQuadroItem> pausada = new ArrayList<>();
            List<AtividadeQuadroItem> concluida = new ArrayList<>();
            for (AtividadeQuadroItem item : itens) {
                switch (item.status()) {
                    case NAO_INICIADA -> naoIniciada.add(item);
                    case EM_ANDAMENTO -> emAndamento.add(item);
                    case PAUSADA -> pausada.add(item);
                    case CONCLUIDA -> concluida.add(item);
                    case NAO_CONCLUIDA -> {
                        // Não é estado de trabalho; nunca é o status atual de uma Atividade.
                    }
                }
            }
            return new ColunasQuadro(List.copyOf(naoIniciada), List.copyOf(emAndamento), List.copyOf(pausada),
                    List.copyOf(concluida));
        }
    }
}
