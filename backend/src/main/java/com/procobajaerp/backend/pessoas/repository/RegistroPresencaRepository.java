package com.procobajaerp.backend.pessoas.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.pessoas.domain.RegistroPresenca;

public interface RegistroPresencaRepository extends JpaRepository<RegistroPresenca, Long> {

    @Query("""
            select r from RegistroPresenca r
            join fetch r.usuario u
            join fetch u.perfil
            left join fetch r.subsistema
            join fetch r.registradoPor rp
            join fetch rp.perfil
            left join fetch r.validadoPor vp
            left join fetch vp.perfil
            order by r.dataRegistro desc, r.id desc
            """)
    List<RegistroPresenca> listarCompletos();

    @Query("""
            select r from RegistroPresenca r
            join fetch r.usuario u
            join fetch u.perfil
            left join fetch r.subsistema
            join fetch r.registradoPor rp
            join fetch rp.perfil
            left join fetch r.validadoPor vp
            left join fetch vp.perfil
            where r.id = :id
            """)
    Optional<RegistroPresenca> buscarCompleto(Long id);

    @Query("""
            select r from RegistroPresenca r
            join fetch r.usuario u
            join fetch u.perfil
            left join fetch r.subsistema
            where r.usuario.id = :usuarioId
            order by r.dataRegistro desc, r.id desc
            """)
    List<RegistroPresenca> listarDoUsuario(Long usuarioId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from RegistroPresenca r where r.id = :id")
    Optional<RegistroPresenca> travar(Long id);

    Optional<RegistroPresenca> findByUsuarioIdAndDataRegistroAndTurno(Long usuarioId, LocalDate dataRegistro,
            String turno);
}
