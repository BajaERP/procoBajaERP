package com.procobajaerp.backend.pessoas.repository;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.pessoas.domain.RegistroDisciplinar;
import com.procobajaerp.backend.pessoas.domain.TipoRegistroPessoas;

public interface RegistroDisciplinarRepository extends JpaRepository<RegistroDisciplinar, Long> {

    @Query("""
            select r from RegistroDisciplinar r
            join fetch r.usuario u
            join fetch u.perfil
            left join fetch r.subsistema
            join fetch r.registradoPor rp
            join fetch rp.perfil
            left join fetch r.encerradoPor ep
            left join fetch ep.perfil
            left join fetch r.comunicadoPor cp
            left join fetch cp.perfil
            left join fetch r.revogadoPor rvp
            left join fetch rvp.perfil
            where r.tipo = :tipo
            order by r.dataOcorrencia desc, r.id desc
            """)
    List<RegistroDisciplinar> listarCompletosPorTipo(TipoRegistroPessoas tipo);

    @Query("""
            select r from RegistroDisciplinar r
            join fetch r.usuario u
            join fetch u.perfil
            left join fetch r.subsistema
            join fetch r.registradoPor rp
            join fetch rp.perfil
            left join fetch r.encerradoPor ep
            left join fetch ep.perfil
            left join fetch r.comunicadoPor cp
            left join fetch cp.perfil
            left join fetch r.revogadoPor rvp
            left join fetch rvp.perfil
            where r.id = :id and r.tipo = :tipo
            """)
    Optional<RegistroDisciplinar> buscarCompletoPorIdETipo(Long id, TipoRegistroPessoas tipo);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from RegistroDisciplinar r where r.id = :id and r.tipo = :tipo")
    Optional<RegistroDisciplinar> travarPorIdETipo(Long id, TipoRegistroPessoas tipo);
}
