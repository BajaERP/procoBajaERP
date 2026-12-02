package com.procobajaerp.backend.eventos.domain;

import java.time.OffsetDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import com.procobajaerp.backend.equipe.domain.Usuario;

/** Registro de auditoria de cada remarcação aplicada a um Evento. */
@Entity
@Table(name = "historico_remarcacoes_eventos")
public class HistoricoRemarcacaoEvento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "evento_id", nullable = false)
    private Evento evento;

    @Column(name = "inicio_anterior", nullable = false)
    private OffsetDateTime inicioAnterior;

    @Column(name = "fim_anterior")
    private OffsetDateTime fimAnterior;

    @Column(name = "inicio_novo", nullable = false)
    private OffsetDateTime inicioNovo;

    @Column(name = "fim_novo")
    private OffsetDateTime fimNovo;

    @Column(columnDefinition = "text")
    private String motivo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "alterado_por_usuario_id", nullable = false)
    private Usuario alteradoPor;

    @Column(name = "alterado_em", nullable = false, updatable = false)
    private OffsetDateTime alteradoEm;

    protected HistoricoRemarcacaoEvento() {
    }

    public HistoricoRemarcacaoEvento(
            Evento evento,
            OffsetDateTime inicioAnterior,
            OffsetDateTime fimAnterior,
            OffsetDateTime inicioNovo,
            OffsetDateTime fimNovo,
            String motivo,
            Usuario alteradoPor,
            OffsetDateTime alteradoEm) {
        this.evento = evento;
        this.inicioAnterior = inicioAnterior;
        this.fimAnterior = fimAnterior;
        this.inicioNovo = inicioNovo;
        this.fimNovo = fimNovo;
        this.motivo = motivo;
        this.alteradoPor = alteradoPor;
        this.alteradoEm = alteradoEm;
    }

    public Long getId() {
        return id;
    }

    public Evento getEvento() {
        return evento;
    }

    public OffsetDateTime getInicioAnterior() {
        return inicioAnterior;
    }

    public OffsetDateTime getFimAnterior() {
        return fimAnterior;
    }

    public OffsetDateTime getInicioNovo() {
        return inicioNovo;
    }

    public OffsetDateTime getFimNovo() {
        return fimNovo;
    }

    public String getMotivo() {
        return motivo;
    }

    public Usuario getAlteradoPor() {
        return alteradoPor;
    }

    public OffsetDateTime getAlteradoEm() {
        return alteradoEm;
    }
}
