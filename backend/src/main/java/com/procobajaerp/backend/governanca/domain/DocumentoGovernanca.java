package com.procobajaerp.backend.governanca.domain;

import java.time.OffsetDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import com.procobajaerp.backend.equipe.domain.Usuario;

@Entity
@Table(name = "documentos_governanca")
public class DocumentoGovernanca {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String titulo;

    @Column(nullable = false, length = 100)
    private String tipo;

    @Column(columnDefinition = "text")
    private String descricao;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "criado_por_usuario_id", nullable = false)
    private Usuario criadoPor;

    @Column(name = "criado_em", nullable = false)
    private OffsetDateTime criadoEm;

    @Column(nullable = false)
    private boolean ativo = true;

    protected DocumentoGovernanca() {
    }

    public DocumentoGovernanca(String titulo, String tipo, String descricao, Usuario criadoPor, OffsetDateTime criadoEm) {
        this.titulo = titulo;
        this.tipo = tipo;
        this.descricao = descricao;
        this.criadoPor = criadoPor;
        this.criadoEm = criadoEm;
        this.ativo = true;
    }

    public Long getId() {
        return id;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getTipo() {
        return tipo;
    }

    public String getDescricao() {
        return descricao;
    }

    public Usuario getCriadoPor() {
        return criadoPor;
    }

    public OffsetDateTime getCriadoEm() {
        return criadoEm;
    }

    public boolean isAtivo() {
        return ativo;
    }
}
