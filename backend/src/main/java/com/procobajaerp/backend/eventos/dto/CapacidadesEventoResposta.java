package com.procobajaerp.backend.eventos.dto;

public record CapacidadesEventoResposta(
        boolean podeEditar,
        boolean podeDesignarResponsaveis,
        boolean podeRemarcar,
        boolean podeCancelar,
        boolean podeGerenciarLogistica,
        boolean podeGerenciarInscricoes,
        boolean podeAutoInscrever,
        boolean podeRegistrarResultados) {
}
