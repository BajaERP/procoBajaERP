package com.procobajaerp.backend.governanca.repository;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.governanca.domain.AceiteGovernanca;

public interface AceiteGovernancaRepository extends JpaRepository<AceiteGovernanca, Long> {

    @Query("""
            select a from AceiteGovernanca a
            join fetch a.usuario u
            join fetch u.perfil
            join fetch a.versao v
            join fetch v.documento d
            where v.id = :versaoId
            order by u.nome asc, a.id asc
            """)
    List<AceiteGovernanca> listarDaVersao(Long versaoId);

    @Query("""
            select a from AceiteGovernanca a
            join fetch a.usuario u
            join fetch u.perfil
            join fetch a.versao v
            join fetch v.documento d
            where u.id = :usuarioId
            order by d.titulo asc, v.numeroVersao desc, a.id desc
            """)
    List<AceiteGovernanca> listarDoUsuario(Long usuarioId);

    @Query("""
            select a from AceiteGovernanca a
            join fetch a.usuario u
            join fetch u.perfil
            join fetch a.versao v
            join fetch v.documento d
            where v.id = :versaoId and u.id = :usuarioId
            """)
    Optional<AceiteGovernanca> buscarPorVersaoEUsuario(Long versaoId, Long usuarioId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from AceiteGovernanca a where a.versao.id = :versaoId and a.usuario.id = :usuarioId")
    Optional<AceiteGovernanca> travarPorVersaoEUsuario(Long versaoId, Long usuarioId);
}
