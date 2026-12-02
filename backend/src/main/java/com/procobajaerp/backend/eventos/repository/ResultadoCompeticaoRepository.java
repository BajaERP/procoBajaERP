package com.procobajaerp.backend.eventos.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.eventos.domain.ResultadoCompeticao;

public interface ResultadoCompeticaoRepository extends JpaRepository<ResultadoCompeticao, Long> {

    @Query("""
            select r from ResultadoCompeticao r
            where r.competicao.eventoId = :competicaoEventoId
            order by r.posicao asc nulls last, r.id asc""")
    List<ResultadoCompeticao> listarPorCompeticao(Long competicaoEventoId);

    Optional<ResultadoCompeticao> findByIdAndCompeticaoEventoId(Long id, Long competicaoEventoId);
}
