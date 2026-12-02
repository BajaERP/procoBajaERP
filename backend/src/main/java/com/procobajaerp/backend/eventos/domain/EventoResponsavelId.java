package com.procobajaerp.backend.eventos.domain;

import java.io.Serializable;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class EventoResponsavelId implements Serializable {

    @Column(name = "evento_id", nullable = false)
    private Long eventoId;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    protected EventoResponsavelId() {
    }

    public EventoResponsavelId(Long eventoId, Long usuarioId) {
        this.eventoId = eventoId;
        this.usuarioId = usuarioId;
    }

    public Long getEventoId() {
        return eventoId;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof EventoResponsavelId that)) {
            return false;
        }
        return Objects.equals(eventoId, that.eventoId) && Objects.equals(usuarioId, that.usuarioId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(eventoId, usuarioId);
    }
}
