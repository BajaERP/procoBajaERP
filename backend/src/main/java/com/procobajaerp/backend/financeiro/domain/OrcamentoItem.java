package com.procobajaerp.backend.financeiro.domain;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "orcamentos_itens")
public class OrcamentoItem {

    @EmbeddedId
    private OrcamentoItemId id;

    @Column(name = "solicitacao_id", nullable = false)
    private Long solicitacaoId;

    @Column(name = "revisao_solicitacao", nullable = false)
    private int revisaoSolicitacao;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal quantidade;

    protected OrcamentoItem() {
    }

    public OrcamentoItem(Long orcamentoId, Long itemId, Long solicitacaoId, int revisaoSolicitacao,
            BigDecimal quantidade) {
        this.id = new OrcamentoItemId(orcamentoId, itemId);
        this.solicitacaoId = solicitacaoId;
        this.revisaoSolicitacao = revisaoSolicitacao;
        this.quantidade = quantidade;
    }

    public OrcamentoItemId getId() {
        return id;
    }

    public Long getOrcamentoId() {
        return id.getOrcamentoId();
    }

    public Long getItemId() {
        return id.getItemId();
    }

    public Long getSolicitacaoId() {
        return solicitacaoId;
    }

    public int getRevisaoSolicitacao() {
        return revisaoSolicitacao;
    }

    public BigDecimal getQuantidade() {
        return quantidade;
    }
}
