package com.procobajaerp.backend.financeiro.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.procobajaerp.backend.financeiro.domain.CategoriaFinanceira;
import com.procobajaerp.backend.financeiro.domain.TipoMovimentacao;

public interface CategoriaFinanceiraRepository extends JpaRepository<CategoriaFinanceira, Long> {

    List<CategoriaFinanceira> findByAtivoTrueOrderByNomeAscIdAsc();

    List<CategoriaFinanceira> findAllByOrderByTipoAscNomeAscIdAsc();

    Optional<CategoriaFinanceira> findByTipoAndNomeIgnoreCase(TipoMovimentacao tipo, String nome);
}
