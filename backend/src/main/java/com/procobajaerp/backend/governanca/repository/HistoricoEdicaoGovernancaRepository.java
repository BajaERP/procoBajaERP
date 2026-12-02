package com.procobajaerp.backend.governanca.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.governanca.domain.HistoricoEdicaoGovernanca;

public interface HistoricoEdicaoGovernancaRepository extends JpaRepository<HistoricoEdicaoGovernanca, Long> {

    @Query("""
            select h from HistoricoEdicaoGovernanca h
            join fetch h.editadoPor ep
            join fetch ep.perfil
            where h.versaoId = :versaoId
            order by h.registradoEm asc, h.id asc
            """)
    List<HistoricoEdicaoGovernanca> listarDaVersao(Long versaoId);

    @Query("""
            select h from HistoricoEdicaoGovernanca h
            join fetch h.editadoPor ep
            join fetch ep.perfil
            where h.versaoId in :versaoIds
            order by h.registradoEm asc, h.id asc
            """)
    List<HistoricoEdicaoGovernanca> listarDasVersoes(Collection<Long> versaoIds);
}
