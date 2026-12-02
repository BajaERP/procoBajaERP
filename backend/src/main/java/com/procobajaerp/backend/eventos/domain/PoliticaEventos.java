package com.procobajaerp.backend.eventos.domain;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.equipe.domain.Usuario;

/** Regras de visibilidade e autorização contextual do Módulo 06. */
public final class PoliticaEventos {

    private PoliticaEventos() {
    }

    public static boolean ehGestaoSuperior(Usuario usuario) {
        Perfil perfil = usuario.getPerfil();
        return perfil == Perfil.CAPITAO_ADMIN || perfil == Perfil.GESTOR;
    }

    public static boolean podeVerEvento(Usuario usuario, Evento evento) {
        if (usuario.getPerfil() == Perfil.ORIENTADOR) {
            return evento.getTipo() == TipoEvento.COMPETICAO;
        }
        return true;
    }

    public static boolean podeGerenciarEvento(Usuario usuario, Evento evento, ReuniaoDetalhe reuniao) {
        if (ehGestaoSuperior(usuario)) {
            return true;
        }
        if (usuario.getPerfil() == Perfil.LIDER && evento.getTipo() == TipoEvento.REUNIAO && reuniao != null) {
            Long subsistemaId = usuario.getSubsistema() == null ? null : usuario.getSubsistema().getId();
            return usuario.getSubsistema() != null
                    && usuario.getSubsistema().isAtivo()
                    && reuniao.isExclusivaDoSubsistema(subsistemaId);
        }
        return false;
    }

    public static boolean podeCriarTipo(Usuario usuario, TipoEvento tipo) {
        if (ehGestaoSuperior(usuario)) {
            return true;
        }
        return usuario.getPerfil() == Perfil.LIDER
                && tipo == TipoEvento.REUNIAO
                && usuario.getSubsistema() != null
                && usuario.getSubsistema().isAtivo();
    }

    public static List<TipoEvento> tiposCriaveis(Usuario usuario) {
        if (ehGestaoSuperior(usuario)) {
            return List.of(TipoEvento.values());
        }
        if (usuario.getPerfil() == Perfil.LIDER
                && usuario.getSubsistema() != null
                && usuario.getSubsistema().isAtivo()) {
            return List.of(TipoEvento.REUNIAO);
        }
        return List.of();
    }

    public static boolean podeGerenciarLogistica(
            Usuario usuario,
            Evento evento,
            Collection<EventoResponsavel> responsaveis) {
        if (evento.isCancelado()) {
            return false;
        }
        if (ehGestaoSuperior(usuario)) {
            return true;
        }
        if (usuario.getPerfil() == Perfil.ORIENTADOR) {
            return false;
        }
        return responsaveis != null && responsaveis.stream()
                .anyMatch(r -> r.getUsuario().getId().equals(usuario.getId()) && r.isGerenciaLogistica());
    }

    public static boolean podeAutoInscrever(Usuario usuario, Evento evento, CompeticaoDetalhe competicao, LocalDate hoje) {
        return !evento.isCancelado()
                && evento.getTipo() == TipoEvento.COMPETICAO
                && usuario.getPerfil() != Perfil.ORIENTADOR
                && competicao != null
                && competicao.janelaAbertaEm(hoje);
    }
}
