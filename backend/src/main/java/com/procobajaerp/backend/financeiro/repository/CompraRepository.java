package com.procobajaerp.backend.financeiro.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.procobajaerp.backend.financeiro.domain.Compra;

public interface CompraRepository extends JpaRepository<Compra, Long> {

    Optional<Compra> findBySolicitacaoId(Long solicitacaoId);
}
