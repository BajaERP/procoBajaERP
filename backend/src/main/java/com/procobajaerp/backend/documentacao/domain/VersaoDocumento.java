package com.procobajaerp.backend.documentacao.domain;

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

/** Versão / revisão registrada para um Documento no Google Drive ({@code versoes_documentos}). */
@Entity
@Table(name = "versoes_documentos")
public class VersaoDocumento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "documento_id", nullable = false)
    private Documento documento;

    @Column(name = "drive_revision_id", length = 255)
    private String driveRevisionId;

    @Column(name = "rotulo_versao", length = 120)
    private String rotuloVersao;

    @Column(name = "modificado_no_drive_em")
    private OffsetDateTime modificadoNoDriveEm;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "modificado_por_usuario_id")
    private Usuario modificadoPor;

    @Column(columnDefinition = "text")
    private String observacoes;

    @Column(name = "registrada_no_erp_em", nullable = false, updatable = false)
    private OffsetDateTime registradaNoErpEm;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "registrada_por_usuario_id")
    private Usuario registradaPor;

    protected VersaoDocumento() {
    }

    public VersaoDocumento(
            Documento documento,
            String driveRevisionId,
            String rotuloVersao,
            OffsetDateTime modificadoNoDriveEm,
            Usuario modificadoPor,
            String observacoes,
            OffsetDateTime registradaNoErpEm,
            Usuario registradaPor) {
        this.documento = documento;
        this.driveRevisionId = driveRevisionId;
        this.rotuloVersao = rotuloVersao;
        this.modificadoNoDriveEm = modificadoNoDriveEm;
        this.modificadoPor = modificadoPor;
        this.observacoes = observacoes;
        this.registradaNoErpEm = registradaNoErpEm;
        this.registradaPor = registradaPor;
    }

    public Long getId() {
        return id;
    }

    public Documento getDocumento() {
        return documento;
    }

    public String getDriveRevisionId() {
        return driveRevisionId;
    }

    public String getRotuloVersao() {
        return rotuloVersao;
    }

    public OffsetDateTime getModificadoNoDriveEm() {
        return modificadoNoDriveEm;
    }

    public Usuario getModificadoPor() {
        return modificadoPor;
    }

    public String getObservacoes() {
        return observacoes;
    }

    public OffsetDateTime getRegistradaNoErpEm() {
        return registradaNoErpEm;
    }

    public Usuario getRegistradaPor() {
        return registradaPor;
    }
}
