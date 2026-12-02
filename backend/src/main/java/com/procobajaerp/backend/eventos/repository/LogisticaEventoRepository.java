package com.procobajaerp.backend.eventos.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.eventos.domain.LogisticaEvento;

public interface LogisticaEventoRepository extends JpaRepository<LogisticaEvento, Long> {

    @Query("""
            select l from LogisticaEvento l
            where l.evento.id = :eventoId
            order by l.inicioEm asc nulls last, l.id asc""")
    List<LogisticaEvento> listarPorEvento(Long eventoId);

    Optional<LogisticaEvento> findByIdAndEventoId(Long id, Long eventoId);
}
