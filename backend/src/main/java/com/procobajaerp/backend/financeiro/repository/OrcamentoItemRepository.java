package com.procobajaerp.backend.financeiro.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.financeiro.domain.OrcamentoItem;
import com.procobajaerp.backend.financeiro.domain.OrcamentoItemId;

public interface OrcamentoItemRepository extends JpaRepository<OrcamentoItem, OrcamentoItemId> {

    List<OrcamentoItem> findByIdOrcamentoIdIn(Collection<Long> orcamentoIds);

    List<OrcamentoItem> findBySolicitacaoIdOrderByIdOrcamentoIdAscIdItemIdAsc(Long solicitacaoId);

    @Modifying
    @Query("delete from OrcamentoItem oi where oi.id.orcamentoId = :orcamentoId")
    void removerPorOrcamento(Long orcamentoId);

    @Modifying
    @Query("delete from OrcamentoItem oi where oi.id.itemId in :itemIds")
    void removerPorItens(Collection<Long> itemIds);
}
