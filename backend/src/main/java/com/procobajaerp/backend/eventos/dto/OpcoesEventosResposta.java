package com.procobajaerp.backend.eventos.dto;

import java.util.List;

import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.eventos.domain.TipoEvento;
import com.procobajaerp.backend.eventos.domain.TipoLogistica;

public record OpcoesEventosResposta(
        CapacidadesModuloEventosResposta capacidadesModulo,
        List<TipoEvento> tipos,
        List<TipoLogistica> tiposLogistica,
        List<SubsistemaResumo> subsistemasAtivos,
        List<UsuarioResumo> membrosAtivos) {

    public record SubsistemaResumo(Long id, String nome, boolean ativo) {
    }

    public record UsuarioResumo(Long id, String nome, boolean ativo, Perfil perfil) {
    }
}
