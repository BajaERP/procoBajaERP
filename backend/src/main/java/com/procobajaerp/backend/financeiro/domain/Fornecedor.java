package com.procobajaerp.backend.financeiro.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "fornecedores")
public class Fornecedor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 180)
    private String nome;

    @Column(name = "documento_fiscal", length = 20)
    private String documentoFiscal;

    @Column(length = 180)
    private String contato;

    @Column(name = "site_url", columnDefinition = "text")
    private String siteUrl;

    @Column(columnDefinition = "text")
    private String observacoes;

    @Column(nullable = false)
    private boolean ativo = true;

    protected Fornecedor() {
    }

    public Fornecedor(String nome, String documentoFiscal, String contato, String siteUrl, String observacoes) {
        this.nome = nome;
        this.documentoFiscal = documentoFiscal;
        this.contato = contato;
        this.siteUrl = siteUrl;
        this.observacoes = observacoes;
        this.ativo = true;
    }

    public void atualizar(String nome, String documentoFiscal, String contato, String siteUrl, String observacoes,
            boolean ativo) {
        this.nome = nome;
        this.documentoFiscal = documentoFiscal;
        this.contato = contato;
        this.siteUrl = siteUrl;
        this.observacoes = observacoes;
        this.ativo = ativo;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getDocumentoFiscal() {
        return documentoFiscal;
    }

    public String getContato() {
        return contato;
    }

    public String getSiteUrl() {
        return siteUrl;
    }

    public String getObservacoes() {
        return observacoes;
    }

    public boolean isAtivo() {
        return ativo;
    }
}
