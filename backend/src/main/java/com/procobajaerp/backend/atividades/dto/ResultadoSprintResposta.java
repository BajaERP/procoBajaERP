package com.procobajaerp.backend.atividades.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import com.procobajaerp.backend.atividades.domain.DesfechoAlocacao;
import com.procobajaerp.backend.atividades.domain.EstadoAtividade;
import com.procobajaerp.backend.atividades.domain.SituacaoSprint;
import com.procobajaerp.backend.atividades.domain.TipoEntradaSprint;
import com.procobajaerp.backend.equipe.dto.Resumo;

public record ResultadoSprintResposta(
        CabecalhoSprintResultado sprint,
        ResumoResultadoSprint resumo,
        List<ItemResultadoPassagem> concluidas,
        List<ItemResultadoPassagem> naoConcluidas,
        List<ItemResultadoRetirada> retiradas,
        List<ItemResultadoPassagem> emAberto) {

    public record CabecalhoSprintResultado(
            Long id,
            String nome,
            LocalDate inicio,
            LocalDate fim,
            OffsetDateTime iniciadaEm,
            OffsetDateTime encerradaEm,
            Resumo encerradaPor,
            SituacaoSprint situacao) {
    }

    public record ResumoResultadoSprint(
            int totalPassagens,
            int concluidas,
            int naoConcluidas,
            int retiradas,
            int emAberto) {
    }

    public record ItemResultadoPassagem(
            Long alocacaoId,
            Long atividadeId,
            String titulo,
            TipoEntradaSprint origem,
            Long transferidaDaAlocacaoId,
            SprintResumo sprintOrigem,
            Resumo transferidaPor,
            String motivoEntrada,
            DesfechoAlocacao desfecho,
            EstadoAtividade estadoNoEncerramento,
            EstadoAtividade estadoAtual,
            boolean reabertaAposEncerramento,
            LocalDate prazoAtual,
            OffsetDateTime entradaEm,
            OffsetDateTime saidaEm,
            DestinoPassagemResumo destino) {
    }

    public record ItemResultadoRetirada(
            Long alocacaoId,
            Long atividadeId,
            String titulo,
            TipoEntradaSprint origem,
            Long transferidaDaAlocacaoId,
            SprintResumo sprintOrigem,
            Resumo transferidaPor,
            String motivoEntrada,
            DesfechoAlocacao desfecho,
            EstadoAtividade estadoNoEncerramento,
            EstadoAtividade estadoAtual,
            boolean reabertaAposEncerramento,
            LocalDate prazoAtual,
            OffsetDateTime entradaEm,
            OffsetDateTime saidaEm,
            Resumo encerradaPor,
            String motivo,
            DestinoPassagemResumo destino) {
    }
}
