package com.procobajaerp.backend.pessoas.domain;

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

@Entity
@Table(name = "historico_observacoes")
public class HistoricoObservacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "registro_id", nullable = false)
    private Long registroId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "alterado_por_usuario_id", nullable = false)
    private Usuario alteradoPor;

    @Column(name = "descricao_anterior", nullable = false, columnDefinition = "text")
    private String descricaoAnterior;

    @Column(nullable = false, columnDefinition = "text")
    private String motivo;

    @Column(name = "alterado_em", nullable = false)
    private OffsetDateTime alteradoEm;

    protected HistoricoObservacao() {
    }

    public HistoricoObservacao(Long registroId, Usuario alteradoPor, String descricaoAnterior,
            String motivo, OffsetDateTime alteradoEm) {
        this.registroId = registroId;
        this.alteradoPor = alteradoPor;
        this.descricaoAnterior = descricaoAnterior;
        this.motivo = motivo;
        this.alteradoEm = alteradoEm;
    }

    public Long getId() {
        return id;
    }

    public Long getRegistroId() {
        return registroId;
    }

    public Usuario getAlteradoPor() {
        return alteradoPor;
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
