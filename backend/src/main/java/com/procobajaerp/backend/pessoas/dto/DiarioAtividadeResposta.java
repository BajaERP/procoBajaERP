package com.procobajaerp.backend.pessoas.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;

import com.procobajaerp.backend.equipe.dto.Resumo;
import com.procobajaerp.backend.pessoas.domain.StatusDiario;

public record DiarioAtividadeResposta(
        Long id,
        Resumo autor,
        LocalDate dataAtividade,
        StatusDiario status,
        String descricao,
        String ultimaVersaoEnviada,
        String motivoUltimaDevolucao,
        String motivoUltimaReabertura,
        String observacaoValidacao,
        OffsetDateTime registradoEm,
        OffsetDateTime enviadoEm,
        Resumo validadoPor,
        OffsetDateTime validadoEm) {
}
