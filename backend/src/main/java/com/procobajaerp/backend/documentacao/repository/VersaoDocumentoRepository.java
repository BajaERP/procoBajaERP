package com.procobajaerp.backend.documentacao.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.documentacao.domain.VersaoDocumento;

public interface VersaoDocumentoRepository extends JpaRepository<VersaoDocumento, Long> {

    @Query("""
            select v from VersaoDocumento v
            left join fetch v.modificadoPor
            left join fetch v.registradaPor
            where v.documento.id = :documentoId
            order by coalesce(v.modificadoNoDriveEm, v.registradaNoErpEm) desc, v.id desc""")
    List<VersaoDocumento> listarPorDocumento(Long documentoId);

    @Query("""
            select v from VersaoDocumento v
            left join fetch v.modificadoPor
            left join fetch v.registradaPor
            where v.documento.id in :documentoIds
            order by v.documento.id asc, coalesce(v.modificadoNoDriveEm, v.registradaNoErpEm) desc, v.id desc""")
    List<VersaoDocumento> listarPorDocumentos(Collection<Long> documentoIds);

    @Query("""
            select v from VersaoDocumento v
            left join fetch v.modificadoPor
            left join fetch v.registradaPor
            where v.id = :versaoId and v.documento.id = :documentoId""")
    Optional<VersaoDocumento> buscarPorIdEDocumento(Long versaoId, Long documentoId);
}
