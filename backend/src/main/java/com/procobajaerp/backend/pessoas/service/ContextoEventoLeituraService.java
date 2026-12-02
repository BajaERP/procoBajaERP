package com.procobajaerp.backend.pessoas.service;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Leitura desacoplada das tabelas de Eventos (Módulo 06) sem declarar entidades JPA concorrentes. */
@Service
@Transactional(readOnly = true)
public class ContextoEventoLeituraService {

    private final JdbcTemplate jdbc;

    public ContextoEventoLeituraService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<EventoContexto> buscarEvento(Long eventoId) {
        List<EventoContexto> encontrados = jdbc.query("""
                SELECT e.id, e.tipo::text AS tipo, e.nome, e.inicio_em, e.fim_em, e.cancelado_em,
                       e.responsavel_principal_usuario_id,
                       COALESCE(r.semanal, false) AS semanal,
                       COALESCE(r.dos_gestores, false) AS dos_gestores
                FROM eventos e
                LEFT JOIN reunioes r ON r.evento_id = e.id
                WHERE e.id = ?
                """, (rs, rowNum) -> {
            long id = rs.getLong("id");
            Set<Long> subsistemasReuniao = new LinkedHashSet<>(jdbc.queryForList(
                    "SELECT subsistema_id FROM reunioes_subsistemas WHERE reuniao_evento_id = ? ORDER BY subsistema_id",
                    Long.class, id));
            Set<Long> responsaveisChamada = new LinkedHashSet<>(jdbc.queryForList(
                    """
                    SELECT usuario_id FROM evento_responsaveis
                    WHERE evento_id = ? AND registra_participacao = true
                    ORDER BY usuario_id
                    """,
                    Long.class, id));
            Set<Long> inscritosConfirmados = new LinkedHashSet<>(jdbc.queryForList(
                    """
                    SELECT usuario_id FROM inscricoes_competicao
                    WHERE competicao_evento_id = ? AND status = 'CONFIRMADA'
                    ORDER BY usuario_id
                    """,
                    Long.class, id));
            return new EventoContexto(
                    id,
                    rs.getString("tipo"),
                    rs.getString("nome"),
                    rs.getObject("inicio_em", OffsetDateTime.class),
                    rs.getObject("fim_em", OffsetDateTime.class),
                    rs.getObject("cancelado_em", OffsetDateTime.class),
                    rs.getObject("responsavel_principal_usuario_id", Long.class),
                    rs.getBoolean("semanal"),
                    rs.getBoolean("dos_gestores"),
                    Set.copyOf(subsistemasReuniao),
                    Set.copyOf(responsaveisChamada),
                    Set.copyOf(inscritosConfirmados));
        }, eventoId);

        return encontrados.isEmpty() ? Optional.empty() : Optional.of(encontrados.get(0));
    }

    public Map<Long, EventoIndicadorInfo> buscarEventosPorIds(Collection<Long> eventoIds) {
        if (eventoIds == null || eventoIds.isEmpty()) {
            return Map.of();
        }
        List<Long> idsUnicos = eventoIds.stream().distinct().toList();
        String placeholders = String.join(",", Collections.nCopies(idsUnicos.size(), "?"));
        List<EventoIndicadorInfo> linhas = jdbc.query(
                "SELECT id, inicio_em, cancelado_em FROM eventos WHERE id IN (" + placeholders + ")",
                (rs, rowNum) -> new EventoIndicadorInfo(
                        rs.getLong("id"),
                        rs.getObject("inicio_em", OffsetDateTime.class),
                        rs.getObject("cancelado_em", OffsetDateTime.class)),
                idsUnicos.toArray());

        Map<Long, EventoIndicadorInfo> resultado = new HashMap<>();
        for (EventoIndicadorInfo info : linhas) {
            resultado.put(info.id(), info);
        }
        return resultado;
    }

    public record EventoContexto(
            Long id,
            String tipo,
            String nome,
            OffsetDateTime inicioEm,
            OffsetDateTime fimEm,
            OffsetDateTime canceladoEm,
            Long responsavelPrincipalUsuarioId,
            boolean semanal,
            boolean dosGestores,
            Set<Long> subsistemasReuniaoIds,
            Set<Long> responsaveisChamadaIds,
            Set<Long> inscritosConfirmadosIds) {

        public boolean isCancelado() {
            return canceladoEm != null;
        }

        public boolean isReuniao() {
            return "REUNIAO".equals(tipo);
        }

        public boolean isCompeticao() {
            return "COMPETICAO".equals(tipo);
        }
    }

    public record EventoIndicadorInfo(
            Long id,
            OffsetDateTime inicioEm,
            OffsetDateTime canceladoEm) {

        public boolean isCancelado() {
            return canceladoEm != null;
        }
    }
}
