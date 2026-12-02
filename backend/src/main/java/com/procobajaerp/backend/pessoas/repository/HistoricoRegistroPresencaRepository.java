package com.procobajaerp.backend.pessoas.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.pessoas.domain.HistoricoRegistroPresenca;

public interface HistoricoRegistroPresencaRepository extends JpaRepository<HistoricoRegistroPresenca, Long> {

    @Query("""
            select h from HistoricoRegistroPresenca h
            join fetch h.alteradoPor ap
            join fetch ap.perfil
            where h.registroPresencaId = :registroPresencaId
            order by h.alteradoEm asc, h.id asc
            """)
    List<HistoricoRegistroPresenca> listarDoRegistro(Long registroPresencaId);
}
