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
@Table(name = "historico_edicoes_governanca")
public class HistoricoEdicaoGovernanca {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "versao_governanca_id", nullable = false)
    private Long versaoId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "editado_por_usuario_id", nullable = false)
    private Usuario editadoPor;

    @Column(name = "resumo_alteracao", nullable = false, columnDefinition = "text")
    private String resumoAlteracao;

    @Column(name = "registrado_em", nullable = false)
    private OffsetDateTime registradoEm;

    protected HistoricoEdicaoGovernanca() {
    }

    public HistoricoEdicaoGovernanca(Long versaoId, Usuario editadoPor, String resumoAlteracao,
            OffsetDateTime registradoEm) {
        this.versaoId = versaoId;
        this.editadoPor = editadoPor;
        this.resumoAlteracao = resumoAlteracao;
        this.registradoEm = registradoEm;
    }

    public Long getId() {
        return id;
    }

    public Long getVersaoId() {
        return versaoId;
    }

    public Usuario getEditadoPor() {
        return editadoPor;
    }

    public String getResumoAlteracao() {
        return resumoAlteracao;
    }

    public OffsetDateTime getRegistradoEm() {
        return registradoEm;
    }
}
