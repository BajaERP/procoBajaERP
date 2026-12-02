package com.procobajaerp.backend.financeiro.domain;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "solicitacoes_itens")
public class SolicitacaoItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "solicitacao_id", nullable = false)
    private Long solicitacaoId;

    @Column(nullable = false, length = 255)
    private String descricao;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal quantidade;

    @Column(length = 30)
    private String unidade;

    @Column(name = "link_referencia", columnDefinition = "text")
    private String linkReferencia;

    @Column(name = "valor_unitario_estimado", precision = 14, scale = 2)
    private BigDecimal valorUnitarioEstimado;

    @Column(columnDefinition = "text")
    private String observacoes;

    @Column(name = "revisao_solicitacao", nullable = false)
    private int revisaoSolicitacao;

    protected SolicitacaoItem() {
    }

    public SolicitacaoItem(Long solicitacaoId, int revisaoSolicitacao, String descricao, BigDecimal quantidade,
            String unidade, String linkReferencia, BigDecimal valorUnitarioEstimado, String observacoes) {
        this.solicitacaoId = solicitacaoId;
        this.revisaoSolicitacao = revisaoSolicitacao;
        this.descricao = descricao;
        this.quantidade = quantidade;
        this.unidade = unidade;
        this.linkReferencia = linkReferencia;
        this.valorUnitarioEstimado = valorUnitarioEstimado;
        this.observacoes = observacoes;
    }

    public void atualizar(String descricao, BigDecimal quantidade, String unidade, String linkReferencia,
            BigDecimal valorUnitarioEstimado, String observacoes) {
        this.descricao = descricao;
        this.quantidade = quantidade;
        this.unidade = unidade;
        this.linkReferencia = linkReferencia;
        this.valorUnitarioEstimado = valorUnitarioEstimado;
        this.observacoes = observacoes;
    }

    public Long getId() {
        return id;
    }

    public Long getSolicitacaoId() {
        return solicitacaoId;
    }

    public String getDescricao() {
        return descricao;
    }

    public BigDecimal getQuantidade() {
        return quantidade;
    }

    public String getUnidade() {
        return unidade;
    }

    public String getLinkReferencia() {
        return linkReferencia;
    }

    public BigDecimal getValorUnitarioEstimado() {
        return valorUnitarioEstimado;
    }

    public String getObservacoes() {
        return observacoes;
    }

    public int getRevisaoSolicitacao() {
        return revisaoSolicitacao;
    }
}
