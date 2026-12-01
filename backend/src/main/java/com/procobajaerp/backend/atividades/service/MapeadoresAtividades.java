package com.procobajaerp.backend.atividades.service;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.procobajaerp.backend.atividades.domain.AlocacaoSprint;
import com.procobajaerp.backend.atividades.domain.Atividade;
import com.procobajaerp.backend.atividades.domain.DesfechoAlocacao;
import com.procobajaerp.backend.atividades.domain.TipoDestinoAlocacao;
import com.procobajaerp.backend.atividades.domain.Sprint;
import com.procobajaerp.backend.atividades.domain.TipoEntradaSprint;
import com.procobajaerp.backend.atividades.dto.DestinoPassagemResumo;
import com.procobajaerp.backend.atividades.dto.SprintResumo;
import com.procobajaerp.backend.atividades.dto.ResponsavelResumo;
import com.procobajaerp.backend.atividades.dto.SubsistemaAtividadeResumo;
import com.procobajaerp.backend.equipe.domain.Subsistema;
import com.procobajaerp.backend.equipe.domain.Usuario;
import com.procobajaerp.backend.equipe.dto.Resumo;

/** Helpers de ordenação e resumo compartilhados entre os services do módulo de Atividades. */
final class MapeadoresAtividades {

    private static final Collator COLLATOR = Collator.getInstance(Locale.of("pt", "BR"));

    static final Comparator<Subsistema> POR_NOME_SUBSISTEMA = Comparator
            .comparing(Subsistema::getNome, COLLATOR)
            .thenComparing(Subsistema::getId);

    static final Comparator<Usuario> POR_NOME_USUARIO = Comparator
            .comparing(Usuario::getNome, COLLATOR)
            .thenComparing(Usuario::getId);

    private MapeadoresAtividades() {
    }

    static List<SubsistemaAtividadeResumo> subsistemasOrdenados(Atividade atividade) {
        return atividade.getSubsistemas().stream()
                .sorted(POR_NOME_SUBSISTEMA)
                .map(SubsistemaAtividadeResumo::de)
                .toList();
    }

    static List<ResponsavelResumo> responsaveisOrdenados(Atividade atividade) {
        return atividade.getResponsaveis().stream()
                .sorted(POR_NOME_USUARIO)
                .map(ResponsavelResumo::de)
                .toList();
    }

    static List<Sprint> ordenarSprints(List<Sprint> lista) {
        List<Sprint> emAndamento = new ArrayList<>();
        List<Sprint> planejadas = new ArrayList<>();
        List<Sprint> encerradas = new ArrayList<>();
        for (Sprint sprint : lista) {
            switch (sprint.getSituacao()) {
                case EM_ANDAMENTO -> emAndamento.add(sprint);
                case PLANEJADA -> planejadas.add(sprint);
                case ENCERRADA -> encerradas.add(sprint);
            }
        }
        planejadas.sort(Comparator.comparing(Sprint::getInicio).thenComparing(Sprint::getId));
        encerradas.sort(Comparator.comparing(Sprint::getEncerradaEm, Comparator.reverseOrder())
                .thenComparing(Sprint::getId, Comparator.reverseOrder()));
        List<Sprint> resultado = new ArrayList<>(lista.size());
        resultado.addAll(emAndamento);
        resultado.addAll(planejadas);
        resultado.addAll(encerradas);
        return resultado;
    }

    static String normalizarTexto(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }

    static DestinoPassagemResumo destinoDaPassagem(AlocacaoSprint passagem, AlocacaoSprint seguinte) {
        if (seguinte != null) {
            return new DestinoPassagemResumo(TipoDestinoAlocacao.SPRINT, SprintResumo.de(seguinte.getSprint()));
        }
        if (passagem.getSaidaEm() == null || passagem.getDesfecho() == DesfechoAlocacao.CONCLUIDA) {
            return null;
        }
        // O arquivamento fecha a alocação no mesmo instante em que arquiva a Atividade.
        if (passagem.isRetiradaAntesEncerramento()
                && passagem.getAtividade().getArquivadaEm() != null
                && passagem.getSaidaEm().isEqual(passagem.getAtividade().getArquivadaEm())) {
            return null;
        }
        return new DestinoPassagemResumo(TipoDestinoAlocacao.BACKLOG, null);
    }

    static Resumo transferidaPorDaPassagem(AlocacaoSprint passagem, Map<Long, AlocacaoSprint> porId) {
        if (passagem.getOrigem() != TipoEntradaSprint.TRANSFERENCIA) {
            return null;
        }
        AlocacaoSprint anterior = passagem.getTransferidaDaAlocacaoId() == null
                ? null
                : porId.get(passagem.getTransferidaDaAlocacaoId());
        if (anterior != null && anterior.getEncerradaPor() != null) {
            return Resumo.de(anterior.getEncerradaPor());
        }
        return Resumo.de(passagem.getTransferidaPor());
    }

    static String motivoEntradaDaPassagem(AlocacaoSprint passagem, Map<Long, AlocacaoSprint> porId) {
        if (passagem.getOrigem() != TipoEntradaSprint.TRANSFERENCIA) {
            return null;
        }
        AlocacaoSprint anterior = passagem.getTransferidaDaAlocacaoId() == null
                ? null
                : porId.get(passagem.getTransferidaDaAlocacaoId());
        if (anterior != null) {
            return anterior.isRetiradaAntesEncerramento() ? anterior.getMotivoTransferencia() : null;
        }
        return !passagem.isRetiradaAntesEncerramento() ? passagem.getMotivoTransferencia() : null;
    }
}
