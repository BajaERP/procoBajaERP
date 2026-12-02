package com.procobajaerp.backend.eventos.domain;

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

/** Compromisso oficial na agenda da equipe (Reunião, Teste de campo, Workshop, Competição ou Outro). */
@Entity
@Table(name = "eventos")
public class Evento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(nullable = false, columnDefinition = "tipo_evento")
    private TipoEvento tipo;

    @Column(nullable = false, length = 200)
    private String nome;

    @Column(columnDefinition = "text")
    private String descricao;

    @Column(name = "inicio_em", nullable = false)
    private OffsetDateTime inicioEm;

    @Column(name = "fim_em")
    private OffsetDateTime fimEm;

    @Column(name = "local_nome", length = 180)
    private String localNome;

    @Column(length = 120)
    private String cidade;

    @Column(length = 2)
    private String uf;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "criado_por_usuario_id", nullable = false)
    private Usuario criadoPor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "responsavel_principal_usuario_id")
    private Usuario responsavelPrincipal;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm;

    @Column(name = "cancelado_em")
    private OffsetDateTime canceladoEm;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cancelado_por_usuario_id")
    private Usuario canceladoPor;

    @Column(name = "motivo_cancelamento", columnDefinition = "text")
    private String motivoCancelamento;

    protected Evento() {
    }

    public Evento(
            TipoEvento tipo,
            String nome,
            String descricao,
            OffsetDateTime inicioEm,
            OffsetDateTime fimEm,
            String localNome,
            String cidade,
            String uf,
            Usuario criadoPor,
            Usuario responsavelPrincipal,
            OffsetDateTime criadoEm) {
        this.tipo = tipo;
        this.nome = nome;
        this.descricao = descricao;
        this.inicioEm = inicioEm;
        this.fimEm = fimEm;
        this.localNome = localNome;
        this.cidade = cidade;
        this.uf = uf;
        this.criadoPor = criadoPor;
        this.responsavelPrincipal = responsavelPrincipal;
        this.criadoEm = criadoEm;
    }

    public void editar(
            String nome,
            String descricao,
            OffsetDateTime inicioEm,
            OffsetDateTime fimEm,
            String localNome,
            String cidade,
            String uf,
            Usuario responsavelPrincipal) {
        this.nome = nome;
        this.descricao = descricao;
        this.inicioEm = inicioEm;
        this.fimEm = fimEm;
        this.localNome = localNome;
        this.cidade = cidade;
        this.uf = uf;
        this.responsavelPrincipal = responsavelPrincipal;
    }

    public void remarcar(OffsetDateTime novoInicio, OffsetDateTime novoFim) {
        this.inicioEm = novoInicio;
        this.fimEm = novoFim;
    }

    public void cancelar(Usuario usuario, String motivo, OffsetDateTime quando) {
        this.canceladoEm = quando;
        this.canceladoPor = usuario;
        this.motivoCancelamento = motivo;
    }

    public boolean isCancelado() {
        return canceladoEm != null;
    }

    public SituacaoEvento situacaoNo(OffsetDateTime agora) {
        if (isCancelado()) {
            return SituacaoEvento.CANCELADO;
        }
        if (agora.isBefore(inicioEm)) {
            return SituacaoEvento.FUTURO;
        }
        if (fimEm != null && !agora.isBefore(fimEm)) {
            return SituacaoEvento.REALIZADO;
        }
        if (fimEm == null && !agora.isBefore(inicioEm)) {
            return SituacaoEvento.REALIZADO;
        }
        return SituacaoEvento.EM_ANDAMENTO;
    }

    public Long getId() {
        return id;
    }

    public TipoEvento getTipo() {
        return tipo;
    }

    public String getNome() {
        return nome;
    }

    public String getDescricao() {
        return descricao;
    }

    public OffsetDateTime getInicioEm() {
        return inicioEm;
    }

    public OffsetDateTime getFimEm() {
        return fimEm;
    }

    public String getLocalNome() {
        return localNome;
    }

    public String getCidade() {
        return cidade;
    }

    public String getUf() {
        return uf;
    }

    public Usuario getCriadoPor() {
        return criadoPor;
    }

    public Usuario getResponsavelPrincipal() {
        return responsavelPrincipal;
    }

    public OffsetDateTime getCriadoEm() {
        return criadoEm;
    }

    public OffsetDateTime getCanceladoEm() {
        return canceladoEm;
    }

    public Usuario getCanceladoPor() {
        return canceladoPor;
    }

    public String getMotivoCancelamento() {
        return motivoCancelamento;
    }
}
