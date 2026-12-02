package com.procobajaerp.backend.eventos.domain;

import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.type.PostgreSQLEnumJdbcType;

/** Dados específicos de um Evento do tipo {@link TipoEvento#COMPETICAO}. */
@Entity
@Table(name = "competicoes")
public class CompeticaoDetalhe {

    @Id
    @Column(name = "evento_id")
    private Long eventoId;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "evento_id", insertable = false, updatable = false)
    private Evento evento;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "tipo_evento", nullable = false, columnDefinition = "tipo_evento")
    private TipoEvento tipoEvento = TipoEvento.COMPETICAO;

    @Column(length = 100)
    private String edicao;

    @Column(name = "desafio_tecnico", columnDefinition = "text")
    private String desafioTecnico;

    @Column(name = "modelo_veiculo", length = 160)
    private String modeloVeiculo;

    @Column(name = "inscricao_inicio")
    private LocalDate inscricaoInicio;

    @Column(name = "inscricao_fim")
    private LocalDate inscricaoFim;

    @Column(columnDefinition = "text")
    private String observacoes;

    protected CompeticaoDetalhe() {
    }

    public CompeticaoDetalhe(
            Long eventoId,
            String edicao,
            String desafioTecnico,
            String modeloVeiculo,
            LocalDate inscricaoInicio,
            LocalDate inscricaoFim,
            String observacoes) {
        this.eventoId = eventoId;
        this.tipoEvento = TipoEvento.COMPETICAO;
        atualizar(edicao, desafioTecnico, modeloVeiculo, inscricaoInicio, inscricaoFim, observacoes);
    }

    public void atualizar(
            String edicao,
            String desafioTecnico,
            String modeloVeiculo,
            LocalDate inscricaoInicio,
            LocalDate inscricaoFim,
            String observacoes) {
        this.edicao = edicao;
        this.desafioTecnico = desafioTecnico;
        this.modeloVeiculo = modeloVeiculo;
        this.inscricaoInicio = inscricaoInicio;
        this.inscricaoFim = inscricaoFim;
        this.observacoes = observacoes;
    }

    public boolean janelaAbertaEm(LocalDate hoje) {
        if (inscricaoInicio != null && hoje.isBefore(inscricaoInicio)) {
            return false;
        }
        return inscricaoFim == null || !hoje.isAfter(inscricaoFim);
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

    public String getEdicao() {
        return edicao;
    }

    public String getDesafioTecnico() {
        return desafioTecnico;
    }

    public String getModeloVeiculo() {
        return modeloVeiculo;
    }

    public LocalDate getInscricaoInicio() {
        return inscricaoInicio;
    }

    public LocalDate getInscricaoFim() {
        return inscricaoFim;
    }

    public String getObservacoes() {
        return observacoes;
    }
}
