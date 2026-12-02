package com.procobajaerp.backend.financeiro.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.procobajaerp.backend.financeiro.domain.CategoriaFinanceira;

public interface CategoriaFinanceiraRepository extends JpaRepository<CategoriaFinanceira, Long> {

    List<CategoriaFinanceira> findByAtivoTrueOrderByNomeAscIdAsc();
}
