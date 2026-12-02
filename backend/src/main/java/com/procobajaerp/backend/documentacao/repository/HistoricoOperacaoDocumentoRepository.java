package com.procobajaerp.backend.documentacao.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.documentacao.domain.HistoricoOperacaoDocumento;

public interface HistoricoOperacaoDocumentoRepository extends JpaRepository<HistoricoOperacaoDocumento, Long> {

    @Query("""
            select h from HistoricoOperacaoDocumento h
            join fetch h.operadoPor
            where h.documento.id = :documentoId
            order by h.operadoEm desc, h.id desc""")
    List<HistoricoOperacaoDocumento> listarPorDocumento(Long documentoId);
}
