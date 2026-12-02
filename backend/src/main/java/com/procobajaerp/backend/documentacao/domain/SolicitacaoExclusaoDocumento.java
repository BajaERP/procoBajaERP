package com.procobajaerp.backend.documentacao.domain;

import java.time.OffsetDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.type.PostgreSQLEnumJdbcType;

import com.procobajaerp.backend.equipe.domain.Usuario;

/** Pedido motivado de exclusão de um Documento e seu estado até confirmação pelo Drive. */
@Entity
@Table(name = "solicitacoes_exclusao_documentos")
public class SolicitacaoExclusaoDocumento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "documento_id", nullable = false)
    private Documento documento;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "solicitante_usuario_id", nullable = false)
    private Usuario solicitante;

    @Column(nullable = false, columnDefinition = "text")
    private String motivo;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(nullable = false, columnDefinition = "status_exclusao_documento")
    private StatusExclusaoDocumento status = StatusExclusaoDocumento.PENDENTE;

    @Column(name = "solicitada_em", nullable = false, updatable = false)
    private OffsetDateTime solicitadaEm;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "analisada_por_usuario_id")
    private Usuario analisadaPor;

    @Column(name = "analisada_em")
    private OffsetDateTime analisadaEm;

    @Column(name = "justificativa_decisao", columnDefinition = "text")
    private String justificativaDecisao;

    @Column(name = "confirmada_no_drive_em")
    private OffsetDateTime confirmadaNoDriveEm;

    protected SolicitacaoExclusaoDocumento() {
    }

    public SolicitacaoExclusaoDocumento(
            Documento documento,
            Usuario solicitante,
            String motivo,
            OffsetDateTime solicitadaEm) {
        this.documento = documento;
        this.solicitante = solicitante;
        this.motivo = motivo;
        this.status = StatusExclusaoDocumento.PENDENTE;
        this.solicitadaEm = solicitadaEm;
    }

    public void aprovar(Usuario decisor, String justificativa, OffsetDateTime quando) {
        this.status = StatusExclusaoDocumento.APROVADA;
        this.analisadaPor = decisor;
        this.analisadaEm = quando;
        this.justificativaDecisao = justificativa;
    }

    public void reprovar(Usuario decisor, String justificativa, OffsetDateTime quando) {
        this.status = StatusExclusaoDocumento.REPROVADA;
        this.analisadaPor = decisor;
        this.analisadaEm = quando;
        this.justificativaDecisao = justificativa;
    }

    public void confirmarNoDrive(OffsetDateTime quando) {
        this.status = StatusExclusaoDocumento.EXECUTADA;
        this.confirmadaNoDriveEm = quando.isBefore(analisadaEm) ? analisadaEm : quando;
    }

    public Long getId() {
        return id;
    }

    public Documento getDocumento() {
        return documento;
    }

    public Usuario getSolicitante() {
        return solicitante;
    }

    public String getMotivo() {
        return motivo;
    }

    public StatusExclusaoDocumento getStatus() {
        return status;
    }

    public OffsetDateTime getSolicitadaEm() {
        return solicitadaEm;
    }

    public Usuario getAnalisadaPor() {
        return analisadaPor;
    }

    public OffsetDateTime getAnalisadaEm() {
        return analisadaEm;
    }

    public String getJustificativaDecisao() {
        return justificativaDecisao;
    }

    public OffsetDateTime getConfirmadaNoDriveEm() {
        return confirmadaNoDriveEm;
    }
}
