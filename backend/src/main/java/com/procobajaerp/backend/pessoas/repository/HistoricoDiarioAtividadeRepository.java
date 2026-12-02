package com.procobajaerp.backend.pessoas.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.pessoas.domain.HistoricoDiarioAtividade;

public interface HistoricoDiarioAtividadeRepository extends JpaRepository<HistoricoDiarioAtividade, Long> {

    @Query("""
            select h from HistoricoDiarioAtividade h
            join fetch h.alteradoPor a
            join fetch a.perfil
            where h.diarioId = :diarioId
            order by h.alteradoEm asc, h.id asc
            """)
    List<HistoricoDiarioAtividade> listarDoDiario(Long diarioId);

    @Query("""
            select h from HistoricoDiarioAtividade h
            join fetch h.alteradoPor a
            join fetch a.perfil
            where h.diarioId in :diarioIds
            order by h.alteradoEm asc, h.id asc
            """)
    List<HistoricoDiarioAtividade> listarDosDiarios(Collection<Long> diarioIds);
}
