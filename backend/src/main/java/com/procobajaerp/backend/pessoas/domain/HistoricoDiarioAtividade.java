package com.procobajaerp.backend.pessoas.domain;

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
@Table(name = "historico_diarios_atividades")
public class HistoricoDiarioAtividade {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "diario_id", nullable = false)
    private Long diarioId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "alterado_por_usuario_id", nullable = false)
    private Usuario alteradoPor;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "status_anterior", columnDefinition = "status_diario")
    private StatusDiario statusAnterior;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "status_novo", nullable = false, columnDefinition = "status_diario")
    private StatusDiario statusNovo;

    @Column(name = "descricao_anterior", columnDefinition = "text")
    private String descricaoAnterior;

    @Column(columnDefinition = "text")
    private String motivo;

    @Column(name = "alterado_em", nullable = false)
    private OffsetDateTime alteradoEm;

    protected HistoricoDiarioAtividade() {
    }

    public HistoricoDiarioAtividade(Long diarioId, Usuario alteradoPor, StatusDiario statusAnterior,
            StatusDiario statusNovo, String descricaoAnterior, String motivo, OffsetDateTime alteradoEm) {
        this.diarioId = diarioId;
        this.alteradoPor = alteradoPor;
        this.statusAnterior = statusAnterior;
        this.statusNovo = statusNovo;
        this.descricaoAnterior = descricaoAnterior;
        this.motivo = motivo;
        this.alteradoEm = alteradoEm;
    }

    public Long getId() {
        return id;
    }

    public Long getDiarioId() {
        return diarioId;
    }

    public Usuario getAlteradoPor() {
        return alteradoPor;
    }

    public StatusDiario getStatusAnterior() {
        return statusAnterior;
    }

    public StatusDiario getStatusNovo() {
        return statusNovo;
    }

    public String getDescricaoAnterior() {
        return descricaoAnterior;
    }

    public String getMotivo() {
        return motivo;
    }

    public OffsetDateTime getAlteradoEm() {
        return alteradoEm;
    }
}
