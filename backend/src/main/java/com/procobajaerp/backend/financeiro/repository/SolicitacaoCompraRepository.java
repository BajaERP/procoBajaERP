package com.procobajaerp.backend.financeiro.repository;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.financeiro.domain.SolicitacaoCompra;

public interface SolicitacaoCompraRepository extends JpaRepository<SolicitacaoCompra, Long> {

    @Query("""
            select s from SolicitacaoCompra s
            join fetch s.solicitante
            order by s.id desc
            """)
    List<SolicitacaoCompra> listarCompletas();

    @Query("""
            select s from SolicitacaoCompra s
            join fetch s.solicitante
            where s.id = :id
            """)
    Optional<SolicitacaoCompra> buscarCompleta(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from SolicitacaoCompra s where s.id = :id")
    Optional<SolicitacaoCompra> travar(Long id);
}
