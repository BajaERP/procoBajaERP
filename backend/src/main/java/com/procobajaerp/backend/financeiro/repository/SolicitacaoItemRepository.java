package com.procobajaerp.backend.financeiro.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.procobajaerp.backend.financeiro.domain.SolicitacaoItem;

public interface SolicitacaoItemRepository extends JpaRepository<SolicitacaoItem, Long> {

    List<SolicitacaoItem> findBySolicitacaoIdOrderByRevisaoSolicitacaoAscIdAsc(Long solicitacaoId);

    List<SolicitacaoItem> findBySolicitacaoIdAndRevisaoSolicitacaoOrderByIdAsc(Long solicitacaoId,
            int revisaoSolicitacao);

    List<SolicitacaoItem> findBySolicitacaoIdInOrderByIdAsc(Collection<Long> solicitacaoIds);
}
