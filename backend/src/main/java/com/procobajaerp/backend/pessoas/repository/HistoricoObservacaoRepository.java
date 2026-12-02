package com.procobajaerp.backend.pessoas.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.pessoas.domain.HistoricoObservacao;

public interface HistoricoObservacaoRepository extends JpaRepository<HistoricoObservacao, Long> {

    @Query("""
            select h from HistoricoObservacao h
            join fetch h.alteradoPor a
            join fetch a.perfil
            where h.registroId = :registroId
            order by h.alteradoEm asc, h.id asc
            """)
    List<HistoricoObservacao> listarDoRegistro(Long registroId);
}
