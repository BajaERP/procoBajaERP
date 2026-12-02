package com.procobajaerp.backend.eventos.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.procobajaerp.backend.eventos.domain.InscricaoCompeticao;
import com.procobajaerp.backend.eventos.domain.StatusInscricaoCompeticao;

public interface InscricaoCompeticaoRepository extends JpaRepository<InscricaoCompeticao, Long> {

    @Query("""
            select i from InscricaoCompeticao i
            join fetch i.usuario u
            join fetch u.perfil
            where i.competicao.eventoId = :competicaoEventoId
            order by i.dataInscricao asc, u.nome asc, i.id asc""")
    List<InscricaoCompeticao> listarPorCompeticao(Long competicaoEventoId);

    @Query("""
            select i from InscricaoCompeticao i
            join fetch i.usuario u
            join fetch u.perfil
            where i.competicao.eventoId = :competicaoEventoId and u.id = :usuarioId""")
    Optional<InscricaoCompeticao> buscarPorCompeticaoEUsuario(Long competicaoEventoId, Long usuarioId);

    @Query("""
            select i from InscricaoCompeticao i
            join fetch i.usuario u
            join fetch u.perfil
            where i.id = :id and i.competicao.eventoId = :competicaoEventoId""")
    Optional<InscricaoCompeticao> buscarPorIdECompeticao(Long id, Long competicaoEventoId);

    long countByCompeticaoEventoIdAndStatusIn(Long competicaoEventoId, List<StatusInscricaoCompeticao> statuses);

    long countByCompeticaoEventoIdAndStatus(Long competicaoEventoId, StatusInscricaoCompeticao status);
}
