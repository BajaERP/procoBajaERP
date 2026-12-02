package com.procobajaerp.backend.eventos.dto;

public record EventoResponsavelResposta(
        OpcoesEventosResposta.UsuarioResumo usuario,
        boolean registraParticipacao,
        boolean gerenciaLogistica) {
}
