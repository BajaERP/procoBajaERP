package com.procobajaerp.backend.eventos.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.eventos.domain.CompeticaoDetalhe;

public interface CompeticaoDetalheRepository extends JpaRepository<CompeticaoDetalhe, Long> {

    List<CompeticaoDetalhe> findByEventoIdIn(Collection<Long> eventoIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CompeticaoDetalhe c where c.eventoId = :eventoId")
    Optional<CompeticaoDetalhe> travar(Long eventoId);
}
