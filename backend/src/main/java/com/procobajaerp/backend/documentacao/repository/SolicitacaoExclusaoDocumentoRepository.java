package com.procobajaerp.backend.documentacao.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.documentacao.domain.SolicitacaoExclusaoDocumento;
import com.procobajaerp.backend.documentacao.domain.StatusExclusaoDocumento;

public interface SolicitacaoExclusaoDocumentoRepository extends JpaRepository<SolicitacaoExclusaoDocumento, Long> {

    @Query("""
            select s from SolicitacaoExclusaoDocumento s
            join fetch s.documento d
            join fetch s.solicitante
            left join fetch s.analisadaPor
            where d.id = :documentoId
            order by s.solicitadaEm desc, s.id desc""")
    List<SolicitacaoExclusaoDocumento> listarPorDocumento(Long documentoId);

    @Query("""
            select s from SolicitacaoExclusaoDocumento s
            join fetch s.documento d
            join fetch d.categoria
            left join fetch d.subsistemasAssociados
            left join fetch d.subsistemasAutorizados
            join fetch s.solicitante
            left join fetch s.analisadaPor
            order by s.solicitadaEm desc, s.id desc""")
    List<SolicitacaoExclusaoDocumento> listarTodasCompletas();

    @Query("""
            select s from SolicitacaoExclusaoDocumento s
            join fetch s.documento d
            join fetch s.solicitante
            left join fetch s.analisadaPor
            where d.id in :documentoIds
            order by s.solicitadaEm desc, s.id desc""")
    List<SolicitacaoExclusaoDocumento> listarPorDocumentos(Collection<Long> documentoIds);

    @Query("""
            select s from SolicitacaoExclusaoDocumento s
            join fetch s.documento d
            join fetch d.categoria
            left join fetch d.subsistemasAssociados
            left join fetch d.subsistemasAutorizados
            join fetch s.solicitante
            left join fetch s.analisadaPor
            where s.id = :id""")
    Optional<SolicitacaoExclusaoDocumento> buscarCompleta(Long id);

    boolean existsByDocumentoIdAndStatus(Long documentoId, StatusExclusaoDocumento status);
}
