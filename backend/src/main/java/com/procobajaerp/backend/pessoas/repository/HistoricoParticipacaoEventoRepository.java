package com.procobajaerp.backend.pessoas.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.pessoas.domain.HistoricoParticipacaoEvento;

public interface HistoricoParticipacaoEventoRepository extends JpaRepository<HistoricoParticipacaoEvento, Long> {

    @Query("""
            select h from HistoricoParticipacaoEvento h
            join fetch h.alteradoPor a
            join fetch a.perfil
            where h.participacaoId = :participacaoId
            order by h.alteradoEm asc, h.id asc
            """)
    List<HistoricoParticipacaoEvento> listarDaParticipacao(Long participacaoId);
}
