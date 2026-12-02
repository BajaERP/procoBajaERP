package com.procobajaerp.backend.financeiro.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.financeiro.domain.RevisaoSolicitacaoCompra;
import com.procobajaerp.backend.financeiro.domain.RevisaoSolicitacaoId;

public interface RevisaoSolicitacaoCompraRepository
        extends JpaRepository<RevisaoSolicitacaoCompra, RevisaoSolicitacaoId> {

    @Query("""
            select r from RevisaoSolicitacaoCompra r
            left join fetch r.evento
            where r.id.solicitacaoId = :solicitacaoId
            order by r.id.numeroRevisao asc
            """)
    List<RevisaoSolicitacaoCompra> listarPorSolicitacao(Long solicitacaoId);

    @Query("""
            select r from RevisaoSolicitacaoCompra r
            left join fetch r.evento
            where r.id.solicitacaoId in :solicitacaoIds
            order by r.id.solicitacaoId asc, r.id.numeroRevisao asc
            """)
    List<RevisaoSolicitacaoCompra> listarPorSolicitacoes(Collection<Long> solicitacaoIds);

    @Query("""
            select r from RevisaoSolicitacaoCompra r
            left join fetch r.evento
            where r.id.solicitacaoId = :solicitacaoId and r.id.numeroRevisao = :numeroRevisao
            """)
    Optional<RevisaoSolicitacaoCompra> buscarRevisao(Long solicitacaoId, int numeroRevisao);
}
