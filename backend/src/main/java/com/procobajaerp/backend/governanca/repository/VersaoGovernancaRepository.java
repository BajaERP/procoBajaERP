package com.procobajaerp.backend.governanca.repository;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.governanca.domain.VersaoGovernanca;

public interface VersaoGovernancaRepository extends JpaRepository<VersaoGovernanca, Long> {

    @Query("""
            select v from VersaoGovernanca v
            join fetch v.documento d
            join fetch v.criadaPor cp
            join fetch cp.perfil
            left join fetch v.aprovadaPor ap
            left join fetch ap.perfil
            left join fetch v.prontaPor pp
            left join fetch pp.perfil
            left join fetch v.fimPor fp
            left join fetch fp.perfil
            order by d.id asc, v.numeroVersao desc, v.id desc
            """)
    List<VersaoGovernanca> listarTodasCompletas();

    @Query("""
            select v from VersaoGovernanca v
            join fetch v.documento d
            join fetch v.criadaPor cp
            join fetch cp.perfil
            left join fetch v.aprovadaPor ap
            left join fetch ap.perfil
            left join fetch v.prontaPor pp
            left join fetch pp.perfil
            left join fetch v.fimPor fp
            left join fetch fp.perfil
            where d.id = :documentoId
            order by v.numeroVersao desc, v.id desc
            """)
    List<VersaoGovernanca> listarDoDocumento(Long documentoId);

    @Query("""
            select v from VersaoGovernanca v
            join fetch v.documento d
            join fetch d.criadoPor dcp
            join fetch dcp.perfil
            join fetch v.criadaPor cp
            join fetch cp.perfil
            left join fetch v.aprovadaPor ap
            left join fetch ap.perfil
            left join fetch v.prontaPor pp
            left join fetch pp.perfil
            left join fetch v.fimPor fp
            left join fetch fp.perfil
            where v.id = :id
            """)
    Optional<VersaoGovernanca> buscarCompleta(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from VersaoGovernanca v where v.id = :id")
    Optional<VersaoGovernanca> travar(Long id);
}
