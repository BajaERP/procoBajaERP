package com.procobajaerp.backend.atividades.service;

import java.time.LocalDate;
import java.util.List;

import com.procobajaerp.backend.atividades.domain.AlocacaoSprint;
import com.procobajaerp.backend.atividades.domain.Atividade;
import com.procobajaerp.backend.atividades.domain.EstadoAtividade;
import com.procobajaerp.backend.atividades.domain.SituacaoSprint;
import com.procobajaerp.backend.atividades.domain.Sprint;
import com.procobajaerp.backend.atividades.domain.TipoEntradaSprint;
import com.procobajaerp.backend.atividades.dto.AlertasAtividadeResumo;
import com.procobajaerp.backend.atividades.dto.AlertasSprintResumo;

/**
 * Alertas e indicações calculados na leitura (#157), conforme a seção 4 do contrato do Módulo 02. Nada aqui é
 * persistido: o resultado depende só dos dados atuais e da data civil {@code hoje} em Brasília.
 */
final class AlertasAtividades {

    private AlertasAtividades() {
    }

    static AlertasSprintResumo daSprint(Sprint sprint, LocalDate hoje) {
        boolean emAndamento = sprint.getSituacao() == SituacaoSprint.EM_ANDAMENTO;
        LocalDate segundaMetade = sprint.dataInicioAlertaPoucoProgresso();
        return new AlertasSprintResumo(
                segundaMetade,
                emAndamento && !hoje.isBefore(segundaMetade),
                emAndamento && !hoje.isBefore(sprint.getFim()));
    }

    /**
     * Quatro sinais independentes, que podem coexistir. {@code passagens} são todas as Alocações da Atividade, com
     * a Sprint carregada.
     */
    static AlertasAtividadeResumo daAtividade(Atividade atividade, List<AlocacaoSprint> passagens, LocalDate hoje) {
        boolean ativa = !atividade.isArquivada();
        AlocacaoSprint aberta = passagens.stream().filter(AlocacaoSprint::isAberta).findFirst().orElse(null);
        EstadoAtividade status = atividade.getStatus();

        boolean poucoProgresso = ativa
                && aberta != null
                && aberta.getSprint().getSituacao() == SituacaoSprint.EM_ANDAMENTO
                && (status == EstadoAtividade.NAO_INICIADA || status == EstadoAtividade.PAUSADA)
                && !hoje.isBefore(aberta.getSprint().dataInicioAlertaPoucoProgresso());
        boolean atrasada = ativa
                && status == EstadoAtividade.EM_ANDAMENTO
                && atividade.getPrazo() != null
                && hoje.isAfter(atividade.getPrazo());
        boolean transferida = passagens.stream().anyMatch(p -> p.getOrigem() == TipoEntradaSprint.TRANSFERENCIA);
        boolean semResponsavelAtivo = ativa && aberta != null && !atividade.temResponsavelAtivo();

        return new AlertasAtividadeResumo(poucoProgresso, atrasada, transferida, semResponsavelAtivo);
    }
}
