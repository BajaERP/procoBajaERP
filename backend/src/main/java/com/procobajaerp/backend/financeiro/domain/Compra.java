package com.procobajaerp.backend.financeiro.domain;

import java.time.LocalDate;
import java.time.OffsetDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "compras")
public class Compra {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "solicitacao_id", nullable = false, unique = true)
    private Long solicitacaoId;

    @Column(name = "revisao_aprovada", nullable = false)
    private int revisaoAprovada;

    @Column(name = "orcamento_escolhido_id")
    private Long orcamentoEscolhidoId;

    @Column(name = "data_prevista_pagamento")
    private LocalDate dataPrevistaPagamento;

    @Column(name = "realizada_em")
    private OffsetDateTime realizadaEm;

    @Column(name = "referencia_pagamento", columnDefinition = "text")
    private String referenciaPagamento;

    @Column(columnDefinition = "text")
    private String observacoes;

    protected Compra() {
    }

    public Compra(Long solicitacaoId, int revisaoAprovada, Long orcamentoEscolhidoId) {
        this.solicitacaoId = solicitacaoId;
        this.revisaoAprovada = revisaoAprovada;
        this.orcamentoEscolhidoId = orcamentoEscolhidoId;
    }

    public void atualizarAprovacao(int revisaoAprovada, Long orcamentoEscolhidoId) {
        this.revisaoAprovada = revisaoAprovada;
        this.orcamentoEscolhidoId = orcamentoEscolhidoId;
        this.dataPrevistaPagamento = null;
    }

    public void definirPrevisaoPagamento(LocalDate dataPrevistaPagamento, String observacoes) {
        this.dataPrevistaPagamento = dataPrevistaPagamento;
        if (observacoes != null) {
            this.observacoes = observacoes;
        }
    }

    public void registrarPagamento(OffsetDateTime realizadaEm, String referenciaPagamento, String observacoes) {
        this.realizadaEm = realizadaEm;
        this.referenciaPagamento = referenciaPagamento;
        if (observacoes != null) {
            this.observacoes = observacoes;
        }
    }

    public void estornarPagamento() {
        this.realizadaEm = null;
        this.referenciaPagamento = null;
    }

    public Long getId() {
        return id;
    }

    public Long getSolicitacaoId() {
        return solicitacaoId;
    }

    public int getRevisaoAprovada() {
        return revisaoAprovada;
    }

    public Long getOrcamentoEscolhidoId() {
        return orcamentoEscolhidoId;
    }

    public LocalDate getDataPrevistaPagamento() {
        return dataPrevistaPagamento;
    }

    public OffsetDateTime getRealizadaEm() {
        return realizadaEm;
    }

    public String getReferenciaPagamento() {
        return referenciaPagamento;
    }

    public String getObservacoes() {
        return observacoes;
    }
}
