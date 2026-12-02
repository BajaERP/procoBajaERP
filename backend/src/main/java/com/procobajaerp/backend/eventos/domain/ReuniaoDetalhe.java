package com.procobajaerp.backend.eventos.domain;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.type.PostgreSQLEnumJdbcType;

import com.procobajaerp.backend.equipe.domain.Subsistema;

/** Dados específicos de um Evento do tipo {@link TipoEvento#REUNIAO}. */
@Entity
@Table(name = "reunioes")
public class ReuniaoDetalhe {

    @Id
    @Column(name = "evento_id")
    private Long eventoId;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "evento_id", insertable = false, updatable = false)
    private Evento evento;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "tipo_evento", nullable = false, columnDefinition = "tipo_evento")
    private TipoEvento tipoEvento = TipoEvento.REUNIAO;

    @Column(columnDefinition = "text")
    private String pauta;

    @Column(columnDefinition = "text")
    private String resumo;

    @Column(nullable = false)
    private boolean semanal;

    @Column(name = "dos_gestores", nullable = false)
    private boolean dosGestores;

    @ManyToMany
    @JoinTable(
            name = "reunioes_subsistemas",
            joinColumns = @JoinColumn(name = "reuniao_evento_id"),
            inverseJoinColumns = @JoinColumn(name = "subsistema_id"))
    private Set<Subsistema> subsistemas = new LinkedHashSet<>();

    protected ReuniaoDetalhe() {
    }

    public ReuniaoDetalhe(
            Long eventoId,
            String pauta,
            String resumo,
            boolean semanal,
            boolean dosGestores,
            Collection<Subsistema> subsistemas) {
        this.eventoId = eventoId;
        this.tipoEvento = TipoEvento.REUNIAO;
        atualizar(pauta, resumo, semanal, dosGestores, subsistemas);
    }

    public void atualizar(
            String pauta,
            String resumo,
            boolean semanal,
            boolean dosGestores,
            Collection<Subsistema> subsistemas) {
        this.pauta = pauta;
        this.resumo = resumo;
        this.semanal = semanal;
        this.dosGestores = dosGestores;
        this.subsistemas.clear();
        if (subsistemas != null) {
            this.subsistemas.addAll(subsistemas);
        }
    }

    public boolean participaDoSubsistema(Long subsistemaId) {
        return subsistemaId != null && subsistemas.stream().anyMatch(s -> s.getId().equals(subsistemaId));
    }

    public boolean isExclusivaDoSubsistema(Long subsistemaId) {
        return !dosGestores && subsistemaId != null && subsistemas.size() == 1 && participaDoSubsistema(subsistemaId);
    }

    public Long getEventoId() {
        return eventoId;
    }

    public Evento getEvento() {
        return evento;
    }

    public TipoEvento getTipoEvento() {
        return tipoEvento;
    }

    public String getPauta() {
        return pauta;
    }

    public String getResumo() {
        return resumo;
    }

    public boolean isSemanal() {
        return semanal;
    }

    public boolean isDosGestores() {
        return dosGestores;
    }

    public Set<Subsistema> getSubsistemas() {
        return subsistemas;
    }
}
