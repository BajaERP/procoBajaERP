package com.procobajaerp.backend.atividades.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.atividades.domain.EstadoAtividade;
import com.procobajaerp.backend.atividades.domain.HistoricoStatusAtividade;

public interface HistoricoStatusAtividadeRepository extends JpaRepository<HistoricoStatusAtividade, Long> {

    @Query("""
            select h from HistoricoStatusAtividade h
            join fetch h.alteradoPor
            where h.atividade.id = :atividadeId
            order by h.alteradoEm desc, h.id desc
            """)
    List<HistoricoStatusAtividade> listarPorAtividade(Long atividadeId);

    @Query("""
            select h from HistoricoStatusAtividade h
            where h.atividade.id in :atividadeIds and h.statusAnterior = :statusAnterior
            """)
    List<HistoricoStatusAtividade> listarReaberturasPorAtividades(Collection<Long> atividadeIds,
            EstadoAtividade statusAnterior);
}
