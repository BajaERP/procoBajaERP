package com.procobajaerp.backend.governanca.repository;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.governanca.domain.DocumentoGovernanca;

public interface DocumentoGovernancaRepository extends JpaRepository<DocumentoGovernanca, Long> {

    @Query("""
            select d from DocumentoGovernanca d
            join fetch d.criadoPor cp
            join fetch cp.perfil
            order by d.titulo asc, d.id asc
            """)
    List<DocumentoGovernanca> listarTodos();

    @Query("""
            select d from DocumentoGovernanca d
            join fetch d.criadoPor cp
            join fetch cp.perfil
            where d.id = :id
            """)
    Optional<DocumentoGovernanca> buscarCompleto(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from DocumentoGovernanca d where d.id = :id")
    Optional<DocumentoGovernanca> travar(Long id);
}
