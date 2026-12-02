package com.procobajaerp.backend.financeiro.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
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
@Table(name = "previsoes_financeiras")
public class PrevisaoFinanceira {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 255)
    private String descricao;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(nullable = false, columnDefinition = "tipo_movimentacao")
    private TipoMovimentacao tipo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "categoria_id", nullable = false)
    private CategoriaFinanceira categoria;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(nullable = false, columnDefinition = "situacao_previsao_financeira")
    private SituacaoPrevisaoFinanceira situacao = SituacaoPrevisaoFinanceira.PENDENTE;

    @Column(name = "movimentacao_efetiva_id", unique = true)
    private Long movimentacaoEfetivaId;

    @Column(name = "valor_estimado", nullable = false, precision = 14, scale = 2)
    private BigDecimal valorEstimado;

    @Column(name = "data_prevista", nullable = false)
    private LocalDate dataPrevista;

    @Column(name = "solicitacao_id")
    private Long solicitacaoId;

    @Column(name = "compra_id")
    private Long compraId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "evento_id")
    private EventoFinanceiroRef evento;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "criada_por_usuario_id", nullable = false)
    private Usuario criadaPor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cancelada_por_usuario_id")
    private Usuario canceladaPor;

    @Column(name = "cancelada_em")
    private OffsetDateTime canceladaEm;

    @Column(name = "motivo_cancelamento", columnDefinition = "text")
    private String motivoCancelamento;

    @Column(name = "atualizada_em")
    private OffsetDateTime atualizadaEm;

    protected PrevisaoFinanceira() {
    }

    public PrevisaoFinanceira(String descricao, TipoMovimentacao tipo, CategoriaFinanceira categoria,
            BigDecimal valorEstimado, LocalDate dataPrevista, Long solicitacaoId, Long compraId,
            EventoFinanceiroRef evento, Usuario criadaPor, OffsetDateTime agora) {
        this.descricao = descricao;
        this.tipo = tipo;
        this.categoria = categoria;
        this.situacao = SituacaoPrevisaoFinanceira.PENDENTE;
        this.valorEstimado = valorEstimado;
        this.dataPrevista = dataPrevista;
        this.solicitacaoId = solicitacaoId;
        this.compraId = compraId;
        this.evento = evento;
        this.criadaPor = criadaPor;
        this.atualizadaEm = agora;
    }

    public void realizar(Long movimentacaoId, OffsetDateTime agora) {
        this.situacao = SituacaoPrevisaoFinanceira.REALIZADA;
        this.movimentacaoEfetivaId = movimentacaoId;
        this.atualizadaEm = agora;
    }

    public void reabrirPendente(OffsetDateTime agora) {
        this.situacao = SituacaoPrevisaoFinanceira.PENDENTE;
        this.movimentacaoEfetivaId = null;
        this.atualizadaEm = agora;
    }

    public void cancelar(Usuario autor, OffsetDateTime agora, String motivo) {
        this.situacao = SituacaoPrevisaoFinanceira.CANCELADA;
        this.movimentacaoEfetivaId = null;
        this.canceladaPor = autor;
        this.canceladaEm = agora;
        this.motivoCancelamento = motivo;
        this.atualizadaEm = agora;
    }

    public void atualizarParaCompra(String descricao, CategoriaFinanceira categoria, BigDecimal valorEstimado,
            LocalDate dataPrevista, EventoFinanceiroRef evento, OffsetDateTime agora) {
        this.descricao = descricao;
        this.categoria = categoria;
        this.valorEstimado = valorEstimado;
        this.dataPrevista = dataPrevista;
        this.evento = evento;
        this.atualizadaEm = agora;
    }

    public Long getId() {
        return id;
    }

    public String getDescricao() {
        return descricao;
    }

    public TipoMovimentacao getTipo() {
        return tipo;
    }

    public CategoriaFinanceira getCategoria() {
        return categoria;
    }

    public SituacaoPrevisaoFinanceira getSituacao() {
        return situacao;
    }

    public Long getMovimentacaoEfetivaId() {
        return movimentacaoEfetivaId;
    }

    public BigDecimal getValorEstimado() {
        return valorEstimado;
    }

    public LocalDate getDataPrevista() {
        return dataPrevista;
    }

    public Long getSolicitacaoId() {
        return solicitacaoId;
    }

    public Long getCompraId() {
        return compraId;
    }

    public EventoFinanceiroRef getEvento() {
        return evento;
    }

    public Usuario getCriadaPor() {
        return criadaPor;
    }

    public Usuario getCanceladaPor() {
        return canceladaPor;
    }

    public OffsetDateTime getCanceladaEm() {
        return canceladaEm;
    }

    public String getMotivoCancelamento() {
        return motivoCancelamento;
    }

    public OffsetDateTime getAtualizadaEm() {
        return atualizadaEm;
    }
}
