package com.procobajaerp.backend.eventos.service;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import com.procobajaerp.backend.eventos.domain.SituacaoChamadaEvento;

/**
 * Leitura desacoplada da tabela {@code participacoes_eventos} (fronteira com Módulo 04).
 * Quando o módulo ainda não gravou chamada para o Evento, degrada graciosamente para {@code NAO_INICIADA}.
 */
@Component
public class ConsultaChamadaEventoAdapter {

    private final JdbcTemplate jdbc;

    public ConsultaChamadaEventoAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public SituacaoChamadaEvento situacaoChamada(Long eventoId) {
        return situacoesPorEventos(List.of(eventoId)).getOrDefault(eventoId, SituacaoChamadaEvento.NAO_INICIADA);
    }

    public Map<Long, SituacaoChamadaEvento> situacoesPorEventos(Collection<Long> eventoIds) {
        Map<Long, SituacaoChamadaEvento> mapa = new HashMap<>();
        if (eventoIds == null || eventoIds.isEmpty()) {
            return mapa;
        }
        String placeholders = String.join(",", eventoIds.stream().map(id -> "?").toList());
        String sql = """
                SELECT evento_id,
                       COUNT(*) AS total,
                       COUNT(*) FILTER (WHERE validado_em IS NOT NULL) AS total_validados
                FROM participacoes_eventos
                WHERE evento_id IN (%s)
                GROUP BY evento_id
                """.formatted(placeholders);
        jdbc.query(sql, rs -> {
            long eventoId = rs.getLong("evento_id");
            long total = rs.getLong("total");
            long validados = rs.getLong("total_validados");
            if (validados > 0) {
                mapa.put(eventoId, SituacaoChamadaEvento.FINALIZADA);
            } else if (total > 0) {
                mapa.put(eventoId, SituacaoChamadaEvento.PENDENTE);
            } else {
                mapa.put(eventoId, SituacaoChamadaEvento.NAO_INICIADA);
            }
        }, eventoIds.toArray());
        return mapa;
    }
}
