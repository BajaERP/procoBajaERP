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
@Table(name = "movimentacoes_financeiras")
public class MovimentacaoFinanceira {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(nullable = false, columnDefinition = "tipo_movimentacao")
    private TipoMovimentacao tipo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "categoria_id", nullable = false)
    private CategoriaFinanceira categoria;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal valor;

    @Column(nullable = false, columnDefinition = "text")
    private String descricao;

    @Column(name = "data_movimentacao", nullable = false)
    private LocalDate dataMovimentacao;

    @Column(name = "compra_id")
    private Long compraId;

    @Column(name = "reembolso_da_compra_id")
    private Long reembolsoDaCompraId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "evento_id")
    private EventoFinanceiroRef evento;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(nullable = false, columnDefinition = "situacao_movimentacao")
    private SituacaoMovimentacao situacao = SituacaoMovimentacao.ATIVA;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "registrado_por_usuario_id", nullable = false)
    private Usuario registradoPor;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cancelada_por_usuario_id")
    private Usuario canceladaPor;

    @Column(name = "cancelada_em")
    private OffsetDateTime canceladaEm;

    @Column(name = "justificativa_cancelamento", columnDefinition = "text")
    private String justificativaCancelamento;

    protected MovimentacaoFinanceira() {
    }

    public MovimentacaoFinanceira(TipoMovimentacao tipo, CategoriaFinanceira categoria, BigDecimal valor,
            String descricao, LocalDate dataMovimentacao, Long compraId, Long reembolsoDaCompraId,
            EventoFinanceiroRef evento, Usuario registradoPor, OffsetDateTime criadoEm) {
        this.tipo = tipo;
        this.categoria = categoria;
        this.valor = valor;
        this.descricao = descricao;
        this.dataMovimentacao = dataMovimentacao;
        this.compraId = compraId;
        this.reembolsoDaCompraId = reembolsoDaCompraId;
        this.evento = evento;
        this.situacao = SituacaoMovimentacao.ATIVA;
        this.registradoPor = registradoPor;
        this.criadoEm = criadoEm;
    }

    public OrigemMovimentacao getOrigem() {
        if (compraId != null) {
            return OrigemMovimentacao.PAGAMENTO_COMPRA;
        }
        if (reembolsoDaCompraId != null) {
            return OrigemMovimentacao.REEMBOLSO_COMPRA;
        }
        return OrigemMovimentacao.AVULSA;
    }

    public void cancelar(Usuario autor, OffsetDateTime agora, String motivo) {
        this.situacao = SituacaoMovimentacao.CANCELADA;
        this.canceladaPor = autor;
        this.canceladaEm = agora;
        this.justificativaCancelamento = motivo;
    }

    public Long getId() {
        return id;
    }

    public TipoMovimentacao getTipo() {
        return tipo;
    }

    public CategoriaFinanceira getCategoria() {
        return categoria;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public String getDescricao() {
        return descricao;
    }

    public LocalDate getDataMovimentacao() {
        return dataMovimentacao;
    }

    public Long getCompraId() {
        return compraId;
    }

    public Long getReembolsoDaCompraId() {
        return reembolsoDaCompraId;
    }

    public EventoFinanceiroRef getEvento() {
        return evento;
    }

    public SituacaoMovimentacao getSituacao() {
        return situacao;
    }

    public Usuario getRegistradoPor() {
        return registradoPor;
    }

    public OffsetDateTime getCriadoEm() {
        return criadoEm;
    }

    public Usuario getCanceladaPor() {
        return canceladaPor;
    }

    public OffsetDateTime getCanceladaEm() {
        return canceladaEm;
    }

    public String getJustificativaCancelamento() {
        return justificativaCancelamento;
    }
}
