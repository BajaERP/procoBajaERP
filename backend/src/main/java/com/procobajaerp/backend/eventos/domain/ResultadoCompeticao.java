package com.procobajaerp.backend.eventos.domain;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Registro de colocação, pontuação ou síntese técnica da equipe em uma modalidade da Competição. */
@Entity
@Table(name = "resultados_competicao")
public class ResultadoCompeticao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "competicao_evento_id", nullable = false)
    private CompeticaoDetalhe competicao;

    @Column(nullable = false, length = 140)
    private String modalidade;

    private Integer posicao;

    @Column(precision = 12, scale = 3)
    private BigDecimal pontuacao;

    @Column(columnDefinition = "text")
    private String descricao;

    protected ResultadoCompeticao() {
    }

    public ResultadoCompeticao(
            CompeticaoDetalhe competicao,
            String modalidade,
            Integer posicao,
            BigDecimal pontuacao,
            String descricao) {
        this.competicao = competicao;
        atualizar(modalidade, posicao, pontuacao, descricao);
    }

    public void atualizar(String modalidade, Integer posicao, BigDecimal pontuacao, String descricao) {
        this.modalidade = modalidade;
        this.posicao = posicao;
        this.pontuacao = pontuacao;
        this.descricao = descricao;
    }

    public Long getId() {
        return id;
    }

    public CompeticaoDetalhe getCompeticao() {
        return competicao;
    }

    public String getModalidade() {
        return modalidade;
    }

    public Integer getPosicao() {
        return posicao;
    }

    public BigDecimal getPontuacao() {
        return pontuacao;
    }

    public String getDescricao() {
        return descricao;
    }
}
