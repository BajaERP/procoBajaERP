package com.procobajaerp.backend.financeiro.domain;

import java.io.Serializable;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class RevisaoSubsistemaId implements Serializable {

    private static final long serialVersionUID = 1L;

    @Column(name = "solicitacao_id", nullable = false)
    private Long solicitacaoId;

    @Column(name = "revisao_solicitacao", nullable = false)
    private Integer revisaoSolicitacao;

    @Column(name = "subsistema_id", nullable = false)
    private Long subsistemaId;

    protected RevisaoSubsistemaId() {
    }

    public RevisaoSubsistemaId(Long solicitacaoId, Integer revisaoSolicitacao, Long subsistemaId) {
        this.solicitacaoId = solicitacaoId;
        this.revisaoSolicitacao = revisaoSolicitacao;
        this.subsistemaId = subsistemaId;
    }

    public Long getSolicitacaoId() {
        return solicitacaoId;
    }

    public Integer getRevisaoSolicitacao() {
        return revisaoSolicitacao;
    }

    public Long getSubsistemaId() {
        return subsistemaId;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof RevisaoSubsistemaId outro)) {
            return false;
        }
        return Objects.equals(solicitacaoId, outro.solicitacaoId)
                && Objects.equals(revisaoSolicitacao, outro.revisaoSolicitacao)
                && Objects.equals(subsistemaId, outro.subsistemaId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(solicitacaoId, revisaoSolicitacao, subsistemaId);
    }
}
