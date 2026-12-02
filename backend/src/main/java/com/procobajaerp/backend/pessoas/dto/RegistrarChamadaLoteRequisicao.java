package com.procobajaerp.backend.pessoas.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.procobajaerp.backend.pessoas.domain.SituacaoPresenca;

public record RegistrarChamadaLoteRequisicao(
        @NotNull(message = "Informe a data de registro da chamada.") LocalDate dataRegistro,
        @Size(max = 50) String turno,
        LocalTime horaInicioPadrao,
        LocalTime horaFimPadrao,
        LocalDate dataSaidaPadrao,
        @NotEmpty(message = "Selecione pelo menos um integrante para salvar a chamada.") List<@Valid ItemChamadaRequisicao> itens) {

    public record ItemChamadaRequisicao(
            @NotNull(message = "Informe o integrante.") Long usuarioId,
            @NotNull(message = "Informe a situação da presença.") SituacaoPresenca situacao,
            Boolean usarHorarioPadrao,
            LocalTime horaInicio,
            LocalTime horaFim,
            LocalDate dataSaida,
            @Size(max = 2000) String justificativa,
            @Size(max = 2000) String observacoes,
            Long subsistemaConfirmadoId,
            @Size(max = 2000) String motivoConfirmacaoVinculo) {
    }
}
