package com.procobajaerp.backend.eventos.domain;

import java.time.OffsetDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.type.PostgreSQLEnumJdbcType;

/** Item de planejamento logístico vinculado a um Evento ({@code logistica_eventos}). */
@Entity
@Table(name = "logistica_eventos")
public class LogisticaEvento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "evento_id", nullable = false)
    private Evento evento;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(nullable = false, columnDefinition = "tipo_logistica")
    private TipoLogistica tipo;

    @Column(columnDefinition = "text")
    private String descricao;

    @Column(name = "local_referencia", length = 255)
    private String localReferencia;

    @Column(name = "inicio_em")
    private OffsetDateTime inicioEm;

    @Column(name = "fim_em")
    private OffsetDateTime fimEm;

    @Column(name = "transporte_compartilhado")
    private Boolean transporteCompartilhado;

    @Column(name = "equipe_parceira", length = 160)
    private String equipeParceira;

    @Column(name = "auxilio_recebido", nullable = false)
    private boolean auxilioRecebido;

    @Column(name = "instituicao_auxilio", length = 160)
    private String instituicaoAuxilio;

    @Column(name = "descricao_auxilio", columnDefinition = "text")
    private String descricaoAuxilio;

    @Column(columnDefinition = "text")
    private String observacoes;

    protected LogisticaEvento() {
    }

    public LogisticaEvento(
            Evento evento,
            TipoLogistica tipo,
            String descricao,
            String localReferencia,
            OffsetDateTime inicioEm,
            OffsetDateTime fimEm,
            Boolean transporteCompartilhado,
            String equipeParceira,
            boolean auxilioRecebido,
            String instituicaoAuxilio,
            String descricaoAuxilio,
            String observacoes) {
        this.evento = evento;
        atualizar(
                tipo,
                descricao,
                localReferencia,
                inicioEm,
                fimEm,
                transporteCompartilhado,
                equipeParceira,
                auxilioRecebido,
                instituicaoAuxilio,
                descricaoAuxilio,
                observacoes);
    }

    public void atualizar(
            TipoLogistica tipo,
            String descricao,
            String localReferencia,
            OffsetDateTime inicioEm,
            OffsetDateTime fimEm,
            Boolean transporteCompartilhado,
            String equipeParceira,
            boolean auxilioRecebido,
            String instituicaoAuxilio,
            String descricaoAuxilio,
            String observacoes) {
        this.tipo = tipo;
        this.descricao = descricao;
        this.localReferencia = localReferencia;
        this.inicioEm = inicioEm;
        this.fimEm = fimEm;
        this.transporteCompartilhado = transporteCompartilhado;
        this.equipeParceira = equipeParceira;
        this.auxilioRecebido = auxilioRecebido;
        this.instituicaoAuxilio = instituicaoAuxilio;
        this.descricaoAuxilio = descricaoAuxilio;
        this.observacoes = observacoes;
    }

    public Long getId() {
        return id;
    }

    public Evento getEvento() {
        return evento;
    }

    public TipoLogistica getTipo() {
        return tipo;
    }

    public String getDescricao() {
        return descricao;
    }

    public String getLocalReferencia() {
        return localReferencia;
    }

    public OffsetDateTime getInicioEm() {
        return inicioEm;
    }

    public OffsetDateTime getFimEm() {
        return fimEm;
    }

    public Boolean getTransporteCompartilhado() {
        return transporteCompartilhado;
    }

    public String getEquipeParceira() {
        return equipeParceira;
    }

    public boolean isAuxilioRecebido() {
        return auxilioRecebido;
    }

    public String getInstituicaoAuxilio() {
        return instituicaoAuxilio;
    }

    public String getDescricaoAuxilio() {
        return descricaoAuxilio;
    }

    public String getObservacoes() {
        return observacoes;
    }
}
