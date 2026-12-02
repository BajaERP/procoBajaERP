package com.procobajaerp.backend.financeiro.domain;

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

@Entity
@Table(name = "aprovacoes_compra")
public class AprovacaoCompra {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "solicitacao_id", nullable = false)
    private Long solicitacaoId;

    @Column(name = "revisao_solicitacao", nullable = false)
    private int revisaoSolicitacao;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "papel_aprovador", nullable = false, columnDefinition = "papel_aprovador")
    private PapelAprovador papelAprovador;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "aprovador_usuario_id", nullable = false)
    private Usuario aprovador;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(nullable = false, columnDefinition = "decisao_aprovacao")
    private DecisaoAprovacao decisao;

    @Column(name = "orcamento_id")
    private Long orcamentoId;

    @Column(columnDefinition = "text")
    private String justificativa;

    @Column(name = "decidido_em", nullable = false, updatable = false)
    private OffsetDateTime decididoEm;

    protected AprovacaoCompra() {
    }

    public AprovacaoCompra(Long solicitacaoId, int revisaoSolicitacao, PapelAprovador papelAprovador,
            Usuario aprovador, DecisaoAprovacao decisao, Long orcamentoId, String justificativa,
            OffsetDateTime decididoEm) {
        this.solicitacaoId = solicitacaoId;
        this.revisaoSolicitacao = revisaoSolicitacao;
        this.papelAprovador = papelAprovador;
        this.aprovador = aprovador;
        this.decisao = decisao;
        this.orcamentoId = orcamentoId;
        this.justificativa = justificativa;
        this.decididoEm = decididoEm;
    }

    public Long getId() {
        return id;
    }

    public Long getSolicitacaoId() {
        return solicitacaoId;
    }

    public int getRevisaoSolicitacao() {
        return revisaoSolicitacao;
    }

    public PapelAprovador getPapelAprovador() {
        return papelAprovador;
    }

    public Usuario getAprovador() {
        return aprovador;
    }

    public DecisaoAprovacao getDecisao() {
        return decisao;
    }

    public Long getOrcamentoId() {
        return orcamentoId;
    }

    public String getJustificativa() {
        return justificativa;
    }

    public OffsetDateTime getDecididoEm() {
        return decididoEm;
    }
}
