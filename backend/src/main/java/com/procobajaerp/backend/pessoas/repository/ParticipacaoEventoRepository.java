package com.procobajaerp.backend.pessoas.repository;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.pessoas.domain.ParticipacaoEvento;

public interface ParticipacaoEventoRepository extends JpaRepository<ParticipacaoEvento, Long> {

    @Query("""
            select p from ParticipacaoEvento p
            join fetch p.usuario u
            join fetch u.perfil
            left join fetch u.subsistema
            join fetch p.registradaPor rp
            join fetch rp.perfil
            left join fetch p.validadoPor vp
            left join fetch vp.perfil
            where p.eventoId = :eventoId
            order by u.nome asc, p.id asc
            """)
    List<ParticipacaoEvento> listarDoEvento(Long eventoId);

    @Query("""
            select p from ParticipacaoEvento p
            join fetch p.usuario u
            join fetch u.perfil
            left join fetch u.subsistema
            join fetch p.registradaPor rp
            join fetch rp.perfil
            left join fetch p.validadoPor vp
            left join fetch vp.perfil
            where p.id = :id
            """)
    Optional<ParticipacaoEvento> buscarCompleta(Long id);

    @Query("""
            select p from ParticipacaoEvento p
            join fetch p.usuario u
            join fetch u.perfil
            left join fetch u.subsistema
            where p.validadoEm is not null
            """)
    List<ParticipacaoEvento> listarValidadas();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from ParticipacaoEvento p where p.id = :id")
    Optional<ParticipacaoEvento> travar(Long id);
}
