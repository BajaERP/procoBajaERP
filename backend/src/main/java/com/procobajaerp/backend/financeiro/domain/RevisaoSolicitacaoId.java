package com.procobajaerp.backend.financeiro.domain;

import java.io.Serializable;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class RevisaoSolicitacaoId implements Serializable {

    private static final long serialVersionUID = 1L;

    @Column(name = "solicitacao_id", nullable = false)
    private Long solicitacaoId;

    @Column(name = "numero_revisao", nullable = false)
    private Integer numeroRevisao;

    protected RevisaoSolicitacaoId() {
    }

    public RevisaoSolicitacaoId(Long solicitacaoId, Integer numeroRevisao) {
        this.solicitacaoId = solicitacaoId;
        this.numeroRevisao = numeroRevisao;
    }

    public Long getSolicitacaoId() {
        return solicitacaoId;
    }

    public Integer getNumeroRevisao() {
        return numeroRevisao;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof RevisaoSolicitacaoId outro)) {
            return false;
        }
        return Objects.equals(solicitacaoId, outro.solicitacaoId)
                && Objects.equals(numeroRevisao, outro.numeroRevisao);
    }

    @Override
    public int hashCode() {
        return Objects.hash(solicitacaoId, numeroRevisao);
    }
}
