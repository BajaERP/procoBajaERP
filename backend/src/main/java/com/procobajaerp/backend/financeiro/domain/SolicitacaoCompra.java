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
@Table(name = "solicitacoes_compra")
public class SolicitacaoCompra {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 180)
    private String titulo;

    @Column(columnDefinition = "text")
    private String descricao;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "solicitante_usuario_id", nullable = false)
    private Usuario solicitante;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(nullable = false, columnDefinition = "escopo_compra")
    private EscopoCompra escopo;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(nullable = false, columnDefinition = "status_compra")
    private StatusCompra status;

    @Column(name = "revisao_atual", nullable = false)
    private int revisaoAtual = 1;

    @Column(name = "criada_em", nullable = false, updatable = false)
    private OffsetDateTime criadaEm;

    @Column(name = "enviada_em")
    private OffsetDateTime enviadaEm;

    @Column(name = "atualizada_em")
    private OffsetDateTime atualizadaEm;

    protected SolicitacaoCompra() {
    }

    public SolicitacaoCompra(String titulo, String descricao, Usuario solicitante, EscopoCompra escopo,
            OffsetDateTime criadaEm) {
        this.titulo = titulo;
        this.descricao = descricao;
        this.solicitante = solicitante;
        this.escopo = escopo;
        this.status = StatusCompra.PLANEJADA;
        this.revisaoAtual = 1;
        this.criadaEm = criadaEm;
        this.atualizadaEm = criadaEm;
    }

    public void atualizarPlanejamento(String titulo, String descricao, EscopoCompra escopo, OffsetDateTime agora) {
        this.titulo = titulo;
        this.descricao = descricao;
        this.escopo = escopo;
        this.atualizadaEm = agora;
    }

    public void enviarParaAprovacao(OffsetDateTime agora) {
        this.status = StatusCompra.AGUARDANDO_APROVACAO;
        this.enviadaEm = agora;
        this.atualizadaEm = agora;
    }

    public void abrirNovaRevisaoPlanejada(int novoNumeroRevisao, OffsetDateTime agora) {
        this.revisaoAtual = novoNumeroRevisao;
        this.status = StatusCompra.PLANEJADA;
        this.atualizadaEm = agora;
    }

    public void cancelar(OffsetDateTime agora) {
        this.status = StatusCompra.CANCELADA;
        this.atualizadaEm = agora;
    }

    public void atualizarStatus(StatusCompra novoStatus, OffsetDateTime agora) {
        this.status = novoStatus;
        this.atualizadaEm = agora;
    }

    public Long getId() {
        return id;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getDescricao() {
        return descricao;
    }

    public Usuario getSolicitante() {
        return solicitante;
    }

    public EscopoCompra getEscopo() {
        return escopo;
    }

    public StatusCompra getStatus() {
        return status;
    }

    public int getRevisaoAtual() {
        return revisaoAtual;
    }

    public OffsetDateTime getCriadaEm() {
        return criadaEm;
    }

    public OffsetDateTime getEnviadaEm() {
        return enviadaEm;
    }

    public OffsetDateTime getAtualizadaEm() {
        return atualizadaEm;
    }
}
