package com.procobajaerp.backend.financeiro.domain;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import com.procobajaerp.backend.equipe.domain.Subsistema;

@Entity
@Table(name = "solicitacoes_compra_subsistemas")
public class RevisaoSubsistema {

    @EmbeddedId
    private RevisaoSubsistemaId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "subsistema_id", insertable = false, updatable = false)
    private Subsistema subsistema;

    protected RevisaoSubsistema() {
    }

    public RevisaoSubsistema(Long solicitacaoId, int revisaoSolicitacao, Subsistema subsistema) {
        this.id = new RevisaoSubsistemaId(solicitacaoId, revisaoSolicitacao, subsistema.getId());
        this.subsistema = subsistema;
    }

    public RevisaoSubsistemaId getId() {
        return id;
    }

    public Long getSolicitacaoId() {
        return id.getSolicitacaoId();
    }

    public int getRevisaoSolicitacao() {
        return id.getRevisaoSolicitacao();
    }

    public Subsistema getSubsistema() {
        return subsistema;
    }
}
