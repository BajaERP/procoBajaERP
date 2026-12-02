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

import org.hibernate.annotations.ColumnTransformer;

import com.procobajaerp.backend.equipe.domain.Usuario;

/** Trilha auditável das operações realizadas sobre um Documento ({@code historico_operacoes_documentos}). */
@Entity
@Table(name = "historico_operacoes_documentos")
public class HistoricoOperacaoDocumento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "documento_id", nullable = false)
    private Documento documento;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "operado_por_usuario_id", nullable = false)
    private Usuario operadoPor;

    @Column(nullable = false, length = 60)
    private String operacao;

    @Column(name = "dados_anteriores", columnDefinition = "jsonb")
    @ColumnTransformer(write = "?::jsonb")
    private String dadosAnteriores;

    @Column(name = "dados_novos", columnDefinition = "jsonb")
    @ColumnTransformer(write = "?::jsonb")
    private String dadosNovos;

    @Column(name = "operado_em", nullable = false, updatable = false)
    private OffsetDateTime operadoEm;

    protected HistoricoOperacaoDocumento() {
    }

    public HistoricoOperacaoDocumento(
            Documento documento,
            Usuario operadoPor,
            String operacao,
            String dadosAnteriores,
            String dadosNovos,
            OffsetDateTime operadoEm) {
        this.documento = documento;
        this.operadoPor = operadoPor;
        this.operacao = operacao;
        this.dadosAnteriores = dadosAnteriores;
        this.dadosNovos = dadosNovos;
        this.operadoEm = operadoEm;
    }

    public Long getId() {
        return id;
    }

    public Documento getDocumento() {
        return documento;
    }

    public Usuario getOperadoPor() {
        return operadoPor;
    }

    public String getOperacao() {
        return operacao;
    }

    public String getDadosAnteriores() {
        return dadosAnteriores;
    }

    public String getDadosNovos() {
        return dadosNovos;
    }

    public OffsetDateTime getOperadoEm() {
        return operadoEm;
    }
}
