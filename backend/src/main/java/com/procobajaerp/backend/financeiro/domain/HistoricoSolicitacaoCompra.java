package com.procobajaerp.backend.financeiro.domain;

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

import com.procobajaerp.backend.equipe.domain.Usuario;

@Entity
@Table(name = "historico_solicitacoes_compra")
public class HistoricoSolicitacaoCompra {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "solicitacao_id", nullable = false)
    private Long solicitacaoId;

    @Column(name = "revisao_solicitacao", nullable = false)
    private int revisaoSolicitacao;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "status_anterior", columnDefinition = "status_compra")
    private StatusCompra statusAnterior;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "status_novo", nullable = false, columnDefinition = "status_compra")
    private StatusCompra statusNovo;

    @Column(columnDefinition = "text")
    private String motivo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "alterado_por_usuario_id", nullable = false)
    private Usuario alteradoPor;

    @Column(name = "alterado_em", nullable = false, updatable = false)
    private OffsetDateTime alteradoEm;

    protected HistoricoSolicitacaoCompra() {
    }

    public HistoricoSolicitacaoCompra(Long solicitacaoId, int revisaoSolicitacao, StatusCompra statusAnterior,
            StatusCompra statusNovo, String motivo, Usuario alteradoPor, OffsetDateTime alteradoEm) {
        this.solicitacaoId = solicitacaoId;
        this.revisaoSolicitacao = revisaoSolicitacao;
        this.statusAnterior = statusAnterior;
        this.statusNovo = statusNovo;
        this.motivo = motivo;
        this.alteradoPor = alteradoPor;
        this.alteradoEm = alteradoEm;
    }

    public Long getId() {
        return id;
    }

    public Long getSolicitacaoId() {
        return solicitacaoId;
    }

    public int getRevisaoSolicitacao() {
        return revisaoSolicitacao;
    }

    public StatusCompra getStatusAnterior() {
        return statusAnterior;
    }

    public StatusCompra getStatusNovo() {
        return statusNovo;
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
