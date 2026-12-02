package com.procobajaerp.backend.financeiro.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.financeiro.domain.PrevisaoFinanceira;
import com.procobajaerp.backend.financeiro.domain.SituacaoPrevisaoFinanceira;

public interface PrevisaoFinanceiraRepository extends JpaRepository<PrevisaoFinanceira, Long> {

    @Query("""
            select p from PrevisaoFinanceira p
            join fetch p.categoria
            join fetch p.criadaPor cp
            join fetch cp.perfil
            left join fetch p.canceladaPor can
            left join fetch can.perfil
            left join fetch p.evento
            order by p.dataPrevista asc, p.id desc
            """)
    List<PrevisaoFinanceira> listarCompletas();

    @Query("""
            select p from PrevisaoFinanceira p
            join fetch p.categoria
            join fetch p.criadaPor cp
            join fetch cp.perfil
            left join fetch p.canceladaPor can
            left join fetch can.perfil
            left join fetch p.evento
            where p.id = :id
            """)
    Optional<PrevisaoFinanceira> buscarCompleta(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PrevisaoFinanceira p where p.id = :id")
    Optional<PrevisaoFinanceira> travar(Long id);

    Optional<PrevisaoFinanceira> findByMovimentacaoEfetivaId(Long movimentacaoEfetivaId);

    @Query("""
            select p from PrevisaoFinanceira p
            join fetch p.categoria
            join fetch p.criadaPor cp
            join fetch cp.perfil
            left join fetch p.canceladaPor can
            left join fetch can.perfil
            left join fetch p.evento
            where p.compraId = :compraId and p.situacao <> :situacaoExcluida
            """)
    Optional<PrevisaoFinanceira> buscarPorCompraNaoCancelada(Long compraId,
            SituacaoPrevisaoFinanceira situacaoExcluida);

    @Query("""
            select p from PrevisaoFinanceira p
            join fetch p.categoria
            join fetch p.criadaPor cp
            join fetch cp.perfil
            left join fetch p.canceladaPor can
            left join fetch can.perfil
            left join fetch p.evento
            where p.compraId in :compraIds and p.situacao <> :situacaoExcluida
            """)
    List<PrevisaoFinanceira> listarPorComprasNaoCanceladas(Collection<Long> compraIds,
            SituacaoPrevisaoFinanceira situacaoExcluida);

    @Query("""
            select p from PrevisaoFinanceira p
            join fetch p.categoria
            join fetch p.criadaPor cp
            join fetch cp.perfil
            left join fetch p.canceladaPor can
            left join fetch can.perfil
            left join fetch p.evento
            where p.evento.id = :eventoId
            order by p.dataPrevista asc, p.id desc
            """)
    List<PrevisaoFinanceira> listarPorEvento(Long eventoId);

    boolean existsByCategoriaId(Long categoriaId);
}
