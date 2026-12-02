package com.procobajaerp.backend.financeiro.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.financeiro.domain.OrcamentoCompra;

public interface OrcamentoCompraRepository extends JpaRepository<OrcamentoCompra, Long> {

    @Query("""
            select o from OrcamentoCompra o
            join fetch o.fornecedor
            where o.solicitacaoId = :solicitacaoId
            order by o.revisaoSolicitacao asc, o.id asc
            """)
    List<OrcamentoCompra> listarPorSolicitacao(Long solicitacaoId);

    @Query("""
            select o from OrcamentoCompra o
            join fetch o.fornecedor
            where o.solicitacaoId = :solicitacaoId and o.revisaoSolicitacao = :revisao
            order by o.id asc
            """)
    List<OrcamentoCompra> listarDaRevisao(Long solicitacaoId, int revisao);

    @Query("""
            select o from OrcamentoCompra o
            join fetch o.fornecedor
            where o.solicitacaoId in :solicitacaoIds
            order by o.id asc
            """)
    List<OrcamentoCompra> listarPorSolicitacoes(Collection<Long> solicitacaoIds);

    @Query("""
            select o from OrcamentoCompra o
            join fetch o.fornecedor
            where o.id = :id and o.solicitacaoId = :solicitacaoId and o.revisaoSolicitacao = :revisao
            """)
    Optional<OrcamentoCompra> buscarDaRevisao(Long id, Long solicitacaoId, int revisao);

    @Query("""
            select o from OrcamentoCompra o
            join fetch o.fornecedor
            where o.id in :ids
            """)
    List<OrcamentoCompra> listarComFornecedorPorIds(Collection<Long> ids);
}
