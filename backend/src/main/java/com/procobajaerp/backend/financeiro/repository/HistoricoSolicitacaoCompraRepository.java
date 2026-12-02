package com.procobajaerp.backend.financeiro.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.financeiro.domain.HistoricoSolicitacaoCompra;

public interface HistoricoSolicitacaoCompraRepository extends JpaRepository<HistoricoSolicitacaoCompra, Long> {

    @Query("""
            select h from HistoricoSolicitacaoCompra h
            join fetch h.alteradoPor
            where h.solicitacaoId = :solicitacaoId
            order by h.alteradoEm desc, h.id desc
            """)
    List<HistoricoSolicitacaoCompra> listarPorSolicitacao(Long solicitacaoId);
}
