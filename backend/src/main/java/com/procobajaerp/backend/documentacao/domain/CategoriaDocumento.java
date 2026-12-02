package com.procobajaerp.backend.documentacao.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Classificação temática independente do controle de confidencialidade ({@code categorias_documentos}). */
@Entity
@Table(name = "categorias_documentos")
public class CategoriaDocumento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 120)
    private String nome;

    @Column(columnDefinition = "text")
    private String descricao;

    protected CategoriaDocumento() {
    }

    public CategoriaDocumento(String nome, String descricao) {
        this.nome = nome;
        this.descricao = descricao;
    }

    public void editar(String nome, String descricao) {
        this.nome = nome;
        this.descricao = descricao;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getDescricao() {
        return descricao;
    }
}
