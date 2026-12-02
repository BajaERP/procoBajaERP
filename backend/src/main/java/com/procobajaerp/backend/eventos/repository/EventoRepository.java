package com.procobajaerp.backend.eventos.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.eventos.domain.Evento;

public interface EventoRepository extends JpaRepository<Evento, Long> {

    @Query("""
            select e from Evento e
            join fetch e.criadoPor
            left join fetch e.responsavelPrincipal
            left join fetch e.canceladoPor
            order by e.inicioEm asc, e.id asc""")
    List<Evento> listarCompletos();

    @Query("""
            select e from Evento e
            join fetch e.criadoPor
            left join fetch e.responsavelPrincipal
            left join fetch e.canceladoPor
            where e.id = :id""")
    Optional<Evento> buscarCompleto(Long id);
}
