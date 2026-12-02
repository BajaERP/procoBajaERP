package com.procobajaerp.backend.pessoas.dto;

import java.util.List;

import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.equipe.dto.Resumo;

public record OpcoesPessoasResposta(
        CapacidadesModuloPessoas capacidades,
        String horaInicioSugerida,
        String horaFimSugerida,
        List<SubsistemaPessoasResumo> subsistemas,
        List<IntegranteOpcao> integrantesEscopo) {

    public record CapacidadesModuloPessoas(
            boolean podeRegistrarChamada,
            boolean podeValidarOuCorrigirPresenca,
            boolean podeConfirmarVinculo,
            boolean podeConsultarIndicadoresIndividuais,
            boolean podeRevisarDiarios,
            boolean podePublicarObservacao,
            boolean podeEncaminharOcorrencia,
            boolean podeAnalisarOcorrencia,
            boolean podeGerenciarAdvertencia,
            boolean podeGerenciarParticipacoes) {
    }

    public record SubsistemaPessoasResumo(Long id, String nome, boolean ativo) {
    }

    public record IntegranteOpcao(Long id, String nome, Perfil perfil, boolean ativo, Resumo subsistema) {
    }
}
