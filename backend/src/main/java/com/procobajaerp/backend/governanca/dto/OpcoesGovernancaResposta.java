package com.procobajaerp.backend.governanca.dto;

import java.util.List;

public record OpcoesGovernancaResposta(
        CapacidadesGovernanca capacidades,
        List<String> tiposExistentes) {

    public record CapacidadesGovernanca(
            boolean podeCriarEditarRascunho,
            boolean podeMarcarPronta,
            boolean podePublicar,
            boolean podeEncerrarOuCancelar,
            boolean podeAcompanharEquipe) {
    }
}
