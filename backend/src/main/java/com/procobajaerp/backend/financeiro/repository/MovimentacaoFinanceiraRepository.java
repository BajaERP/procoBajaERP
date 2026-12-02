package com.procobajaerp.backend.financeiro.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.financeiro.domain.MovimentacaoFinanceira;

public interface MovimentacaoFinanceiraRepository extends JpaRepository<MovimentacaoFinanceira, Long> {

    @Query("""
            select m from MovimentacaoFinanceira m
            join fetch m.categoria
            join fetch m.registradoPor rp
            join fetch rp.perfil
            left join fetch m.canceladaPor cp
            left join fetch cp.perfil
            left join fetch m.evento
            order by m.dataMovimentacao desc, m.id desc
            """)
    List<MovimentacaoFinanceira> listarCompletas();

    @Query("""
            select m from MovimentacaoFinanceira m
            join fetch m.categoria
            join fetch m.registradoPor rp
            join fetch rp.perfil
            left join fetch m.canceladaPor cp
            left join fetch cp.perfil
            left join fetch m.evento
            where m.id = :id
            """)
    Optional<MovimentacaoFinanceira> buscarCompleta(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from MovimentacaoFinanceira m where m.id = :id")
    Optional<MovimentacaoFinanceira> travar(Long id);

    @Query("""
            select m from MovimentacaoFinanceira m
            join fetch m.categoria
            join fetch m.registradoPor rp
            join fetch rp.perfil
            left join fetch m.canceladaPor cp
            left join fetch cp.perfil
            left join fetch m.evento
            where m.compraId = :compraId and m.situacao = com.procobajaerp.backend.financeiro.domain.SituacaoMovimentacao.ATIVA
            """)
    Optional<MovimentacaoFinanceira> buscarAtivaDaCompra(Long compraId);

    @Query("""
            select m from MovimentacaoFinanceira m
            join fetch m.categoria
            join fetch m.registradoPor rp
            join fetch rp.perfil
            left join fetch m.canceladaPor cp
            left join fetch cp.perfil
            left join fetch m.evento
            where m.compraId in :compraIds and m.situacao = com.procobajaerp.backend.financeiro.domain.SituacaoMovimentacao.ATIVA
            """)
    List<MovimentacaoFinanceira> listarAtivasDasCompras(Collection<Long> compraIds);

    @Query("""
            select m from MovimentacaoFinanceira m
            join fetch m.categoria
            join fetch m.registradoPor rp
            join fetch rp.perfil
            left join fetch m.canceladaPor cp
            left join fetch cp.perfil
            left join fetch m.evento
            where m.reembolsoDaCompraId = :compraId
            order by m.dataMovimentacao asc, m.id asc
            """)
    List<MovimentacaoFinanceira> listarReembolsosDaCompra(Long compraId);

    @Query("""
            select m from MovimentacaoFinanceira m
            join fetch m.categoria
            join fetch m.registradoPor rp
            join fetch rp.perfil
            left join fetch m.canceladaPor cp
            left join fetch cp.perfil
            left join fetch m.evento
            where m.reembolsoDaCompraId in :compraIds
              and m.situacao = com.procobajaerp.backend.financeiro.domain.SituacaoMovimentacao.ATIVA
            order by m.dataMovimentacao asc, m.id asc
            """)
    List<MovimentacaoFinanceira> listarReembolsosAtivosDasCompras(Collection<Long> compraIds);

    @Query("""
            select m from MovimentacaoFinanceira m
            join fetch m.categoria
            join fetch m.registradoPor rp
            join fetch rp.perfil
            left join fetch m.canceladaPor cp
            left join fetch cp.perfil
            left join fetch m.evento
            where m.evento.id = :eventoId
            order by m.dataMovimentacao desc, m.id desc
            """)
    List<MovimentacaoFinanceira> listarPorEvento(Long eventoId);

    boolean existsByCategoriaId(Long categoriaId);
}
