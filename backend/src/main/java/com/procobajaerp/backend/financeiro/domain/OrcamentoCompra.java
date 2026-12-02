package com.procobajaerp.backend.financeiro.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "orcamentos_compra")
public class OrcamentoCompra {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "solicitacao_id", nullable = false)
    private Long solicitacaoId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "fornecedor_id", nullable = false)
    private Fornecedor fornecedor;

    @Column(name = "revisao_solicitacao", nullable = false)
    private int revisaoSolicitacao;

    @Column(name = "link_orcamento", nullable = false, columnDefinition = "text")
    private String linkOrcamento;

    @Column(name = "valor_total", nullable = false, precision = 14, scale = 2)
    private BigDecimal valorTotal;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(nullable = false, length = 3, columnDefinition = "char(3)")
    private String moeda = "BRL";

    @Column(name = "data_cotacao")
    private LocalDate dataCotacao;

    @Column(columnDefinition = "text")
    private String observacoes;

    protected OrcamentoCompra() {
    }

    public OrcamentoCompra(Long solicitacaoId, int revisaoSolicitacao, Fornecedor fornecedor, String linkOrcamento,
            BigDecimal valorTotal, String moeda, LocalDate dataCotacao, String observacoes) {
        this.solicitacaoId = solicitacaoId;
        this.revisaoSolicitacao = revisaoSolicitacao;
        this.fornecedor = fornecedor;
        this.linkOrcamento = linkOrcamento;
        this.valorTotal = valorTotal;
        this.moeda = moeda;
        this.dataCotacao = dataCotacao;
        this.observacoes = observacoes;
    }

    public void atualizar(Fornecedor fornecedor, String linkOrcamento, BigDecimal valorTotal, String moeda,
            LocalDate dataCotacao, String observacoes) {
        this.fornecedor = fornecedor;
        this.linkOrcamento = linkOrcamento;
        this.valorTotal = valorTotal;
        this.moeda = moeda;
        this.dataCotacao = dataCotacao;
        this.observacoes = observacoes;
    }

    public Long getId() {
        return id;
    }

    public Long getSolicitacaoId() {
        return solicitacaoId;
    }

    public Fornecedor getFornecedor() {
        return fornecedor;
    }

    public int getRevisaoSolicitacao() {
        return revisaoSolicitacao;
    }

    public String getLinkOrcamento() {
        return linkOrcamento;
    }

    public BigDecimal getValorTotal() {
        return valorTotal;
    }

    public String getMoeda() {
        return moeda;
    }

    public LocalDate getDataCotacao() {
        return dataCotacao;
    }

    public String getObservacoes() {
        return observacoes;
    }
}
