package com.procobajaerp.backend.eventos.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.eventos.domain.EventoResponsavel;
import com.procobajaerp.backend.eventos.domain.EventoResponsavelId;

public interface EventoResponsavelRepository extends JpaRepository<EventoResponsavel, EventoResponsavelId> {

    @Query("""
            select er from EventoResponsavel er
            join fetch er.usuario u
            join fetch u.perfil
            where er.evento.id = :eventoId
            order by u.nome asc, u.id asc""")
    List<EventoResponsavel> listarPorEvento(Long eventoId);

    @Query("""
            select er from EventoResponsavel er
            join fetch er.usuario u
            join fetch u.perfil
            where er.evento.id in :eventoIds
            order by er.evento.id asc, u.nome asc, u.id asc""")
    List<EventoResponsavel> listarPorEventos(Collection<Long> eventoIds);

    void deleteByEventoId(Long eventoId);
}
