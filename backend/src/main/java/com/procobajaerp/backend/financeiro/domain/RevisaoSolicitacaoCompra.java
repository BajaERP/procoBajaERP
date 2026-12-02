package com.procobajaerp.backend.financeiro.domain;

import java.time.OffsetDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.type.PostgreSQLEnumJdbcType;

@Entity
@Table(name = "revisoes_solicitacoes_compra")
public class RevisaoSolicitacaoCompra {

    @EmbeddedId
    private RevisaoSolicitacaoId id;

    @Column(name = "titulo_snapshot", nullable = false, length = 180)
    private String tituloSnapshot;

    @Column(name = "descricao_snapshot", columnDefinition = "text")
    private String descricaoSnapshot;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "escopo_snapshot", nullable = false, columnDefinition = "escopo_compra")
    private EscopoCompra escopoSnapshot;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "evento_id")
    private EventoFinanceiroRef evento;

    @Column(name = "criada_em", nullable = false, updatable = false)
    private OffsetDateTime criadaEm;

    @Column(name = "enviada_em")
    private OffsetDateTime enviadaEm;

    @Column(columnDefinition = "text")
    private String observacoes;

    protected RevisaoSolicitacaoCompra() {
    }

    public RevisaoSolicitacaoCompra(Long solicitacaoId, int numeroRevisao, String tituloSnapshot,
            String descricaoSnapshot, EscopoCompra escopoSnapshot, EventoFinanceiroRef evento,
            OffsetDateTime criadaEm, String observacoes) {
        this.id = new RevisaoSolicitacaoId(solicitacaoId, numeroRevisao);
        this.tituloSnapshot = tituloSnapshot;
        this.descricaoSnapshot = descricaoSnapshot;
        this.escopoSnapshot = escopoSnapshot;
        this.evento = evento;
        this.criadaEm = criadaEm;
        this.observacoes = observacoes;
    }

    public void atualizarSnapshot(String tituloSnapshot, String descricaoSnapshot, EscopoCompra escopoSnapshot,
            EventoFinanceiroRef evento, String observacoes) {
        this.tituloSnapshot = tituloSnapshot;
        this.descricaoSnapshot = descricaoSnapshot;
        this.escopoSnapshot = escopoSnapshot;
        this.evento = evento;
        this.observacoes = observacoes;
    }

    public void marcarEnviada(OffsetDateTime enviadaEm, String observacoes) {
        this.enviadaEm = enviadaEm;
        if (observacoes != null) {
            this.observacoes = observacoes;
        }
    }

    public RevisaoSolicitacaoId getId() {
        return id;
    }

    public Long getSolicitacaoId() {
        return id.getSolicitacaoId();
    }

    public int getNumeroRevisao() {
        return id.getNumeroRevisao();
    }

    public String getTituloSnapshot() {
        return tituloSnapshot;
    }

    public String getDescricaoSnapshot() {
        return descricaoSnapshot;
    }

    public EscopoCompra getEscopoSnapshot() {
        return escopoSnapshot;
    }

    public EventoFinanceiroRef getEvento() {
        return evento;
    }

    public OffsetDateTime getCriadaEm() {
        return criadaEm;
    }

    public OffsetDateTime getEnviadaEm() {
        return enviadaEm;
    }

    public String getObservacoes() {
        return observacoes;
    }

    public boolean isEnviada() {
        return enviadaEm != null;
    }
}
