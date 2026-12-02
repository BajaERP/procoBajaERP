package com.procobajaerp.backend.eventos.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.eventos.domain.HistoricoRemarcacaoEvento;

public interface HistoricoRemarcacaoEventoRepository extends JpaRepository<HistoricoRemarcacaoEvento, Long> {

    @Query("""
            select h from HistoricoRemarcacaoEvento h
            join fetch h.alteradoPor
            where h.evento.id = :eventoId
            order by h.alteradoEm desc, h.id desc""")
    List<HistoricoRemarcacaoEvento> listarPorEvento(Long eventoId);
}
