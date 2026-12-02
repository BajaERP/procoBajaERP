package com.procobajaerp.backend.eventos.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.procobajaerp.backend.eventos.domain.CompeticaoDetalhe;

public interface CompeticaoDetalheRepository extends JpaRepository<CompeticaoDetalhe, Long> {

    List<CompeticaoDetalhe> findByEventoIdIn(Collection<Long> eventoIds);
}
