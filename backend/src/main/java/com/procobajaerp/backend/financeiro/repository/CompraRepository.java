package com.procobajaerp.backend.financeiro.repository;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.financeiro.domain.Compra;

public interface CompraRepository extends JpaRepository<Compra, Long> {

    Optional<Compra> findBySolicitacaoId(Long solicitacaoId);

    List<Compra> findAllByOrderByIdDesc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Compra c where c.id = :id")
    Optional<Compra> travar(Long id);
}
