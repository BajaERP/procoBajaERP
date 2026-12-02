package com.procobajaerp.backend.pessoas.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.pessoas.domain.DiarioAtividade;

public interface DiarioAtividadeRepository extends JpaRepository<DiarioAtividade, Long> {

    @Query("""
            select d from DiarioAtividade d
            join fetch d.usuario u
            join fetch u.perfil
            left join fetch d.validadoPor vp
            left join fetch vp.perfil
            order by d.dataAtividade desc, d.id desc
            """)
    List<DiarioAtividade> listarCompletos();

    @Query("""
            select d from DiarioAtividade d
            join fetch d.usuario u
            join fetch u.perfil
            left join fetch d.validadoPor vp
            left join fetch vp.perfil
            where d.id = :id
            """)
    Optional<DiarioAtividade> buscarCompleto(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from DiarioAtividade d where d.id = :id")
    Optional<DiarioAtividade> travar(Long id);

    boolean existsByUsuarioIdAndDataAtividade(Long usuarioId, LocalDate dataAtividade);
}
