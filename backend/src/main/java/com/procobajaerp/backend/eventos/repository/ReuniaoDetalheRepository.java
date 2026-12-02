package com.procobajaerp.backend.eventos.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.eventos.domain.ReuniaoDetalhe;

public interface ReuniaoDetalheRepository extends JpaRepository<ReuniaoDetalhe, Long> {

    @Query("select distinct r from ReuniaoDetalhe r left join fetch r.subsistemas where r.eventoId = :eventoId")
    Optional<ReuniaoDetalhe> buscarCompleto(Long eventoId);

    @Query("select distinct r from ReuniaoDetalhe r left join fetch r.subsistemas where r.eventoId in :eventoIds")
    List<ReuniaoDetalhe> buscarCompletos(Collection<Long> eventoIds);
}
