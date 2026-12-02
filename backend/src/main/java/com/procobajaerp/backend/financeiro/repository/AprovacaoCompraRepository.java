package com.procobajaerp.backend.financeiro.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.financeiro.domain.AprovacaoCompra;

public interface AprovacaoCompraRepository extends JpaRepository<AprovacaoCompra, Long> {

    @Query("""
            select a from AprovacaoCompra a
            join fetch a.aprovador ap
            join fetch ap.perfil
            where a.solicitacaoId = :solicitacaoId and a.revisaoSolicitacao = :revisao
            order by a.decididoEm asc, a.id asc
            """)
    List<AprovacaoCompra> listarDaRevisao(Long solicitacaoId, int revisao);

    @Query("""
            select a from AprovacaoCompra a
            join fetch a.aprovador ap
            join fetch ap.perfil
            where a.solicitacaoId = :solicitacaoId
            order by a.revisaoSolicitacao asc, a.decididoEm asc, a.id asc
            """)
    List<AprovacaoCompra> listarPorSolicitacao(Long solicitacaoId);
}
