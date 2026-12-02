package com.procobajaerp.backend.financeiro.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.procobajaerp.backend.financeiro.domain.Fornecedor;

public interface FornecedorRepository extends JpaRepository<Fornecedor, Long> {

    List<Fornecedor> findAllByOrderByNomeAscIdAsc();

    List<Fornecedor> findByAtivoTrueOrderByNomeAscIdAsc();
}
