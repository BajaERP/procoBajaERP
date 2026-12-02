package com.procobajaerp.backend.financeiro.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.financeiro.domain.RevisaoSubsistema;
import com.procobajaerp.backend.financeiro.domain.RevisaoSubsistemaId;

public interface RevisaoSubsistemaRepository extends JpaRepository<RevisaoSubsistema, RevisaoSubsistemaId> {

    @Query("""
            select rs from RevisaoSubsistema rs
            join fetch rs.subsistema sub
            where rs.id.solicitacaoId = :solicitacaoId
            order by sub.nome asc, sub.id asc
            """)
    List<RevisaoSubsistema> listarPorSolicitacao(Long solicitacaoId);

    @Query("""
            select rs from RevisaoSubsistema rs
            join fetch rs.subsistema sub
            where rs.id.solicitacaoId in :solicitacaoIds
            order by sub.nome asc, sub.id asc
            """)
    List<RevisaoSubsistema> listarPorSolicitacoes(Collection<Long> solicitacaoIds);

    @Modifying
    @Query("""
            delete from RevisaoSubsistema rs
            where rs.id.solicitacaoId = :solicitacaoId and rs.id.revisaoSolicitacao = :revisao
            """)
    void removerDaRevisao(Long solicitacaoId, int revisao);
}
