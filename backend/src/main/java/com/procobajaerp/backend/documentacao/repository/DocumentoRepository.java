package com.procobajaerp.backend.documentacao.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.documentacao.domain.Documento;

public interface DocumentoRepository extends JpaRepository<Documento, Long> {

    @Query("""
            select distinct d from Documento d
            join fetch d.categoria
            left join fetch d.enviadoPor u
            left join fetch u.perfil
            left join fetch d.subsistemasAssociados
            left join fetch d.subsistemasAutorizados
            order by d.cadastradoNoErpEm desc, d.id desc""")
    List<Documento> listarCompletos();

    @Query("""
            select distinct d from Documento d
            join fetch d.categoria
            left join fetch d.enviadoPor u
            left join fetch u.perfil
            left join fetch d.subsistemasAssociados
            left join fetch d.subsistemasAutorizados
            where d.id = :id""")
    Optional<Documento> buscarCompleto(Long id);

    Optional<Documento> findByDriveFileId(String driveFileId);
}
