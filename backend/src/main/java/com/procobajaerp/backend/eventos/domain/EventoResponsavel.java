package com.procobajaerp.backend.eventos.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;

import com.procobajaerp.backend.equipe.domain.Usuario;

/** Papéis operacionais independentes atribuídos a um integrante em um Evento. */
@Entity
@Table(name = "evento_responsaveis")
public class EventoResponsavel {

    @EmbeddedId
    private EventoResponsavelId id;

    @MapsId("eventoId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "evento_id", nullable = false)
    private Evento evento;

    @MapsId("usuarioId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(name = "registra_participacao", nullable = false)
    private boolean registraParticipacao;

    @Column(name = "gerencia_logistica", nullable = false)
    private boolean gerenciaLogistica;

    protected EventoResponsavel() {
    }

    public EventoResponsavel(Evento evento, Usuario usuario, boolean registraParticipacao, boolean gerenciaLogistica) {
        this.id = new EventoResponsavelId(evento.getId(), usuario.getId());
        this.evento = evento;
        this.usuario = usuario;
        this.registraParticipacao = registraParticipacao;
        this.gerenciaLogistica = gerenciaLogistica;
    }

    public void definirPapeis(boolean registraParticipacao, boolean gerenciaLogistica) {
        this.registraParticipacao = registraParticipacao;
        this.gerenciaLogistica = gerenciaLogistica;
    }

    public void definirRegistraParticipacao(boolean registraParticipacao) {
        this.registraParticipacao = registraParticipacao;
    }

    public void definirGerenciaLogistica(boolean gerenciaLogistica) {
        this.gerenciaLogistica = gerenciaLogistica;
    }

    public EventoResponsavelId getId() {
        return id;
    }

    public Evento getEvento() {
        return evento;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public boolean isRegistraParticipacao() {
        return registraParticipacao;
    }

    public boolean isGerenciaLogistica() {
        return gerenciaLogistica;
    }
}
