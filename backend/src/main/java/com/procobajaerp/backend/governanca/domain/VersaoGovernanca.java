package com.procobajaerp.backend.governanca.domain;

import java.time.Instant;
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
@Table(name = "versoes_governanca")
public class VersaoGovernanca {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "documento_governanca_id", nullable = false)
    private DocumentoGovernanca documento;

    @Column(name = "numero_versao", nullable = false)
    private int numeroVersao;

    @Column(nullable = false, columnDefinition = "text")
    private String conteudo;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(nullable = false, columnDefinition = "status_versao_governanca")
    private StatusVersaoGovernanca status;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "criada_por_usuario_id", nullable = false)
    private Usuario criadaPor;

    @Column(name = "criada_em", nullable = false)
    private OffsetDateTime criadaEm;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "aprovada_por_usuario_id")
    private Usuario aprovadaPor;

    @Column(name = "aprovada_em")
    private OffsetDateTime aprovadaEm;

    @Column(name = "publicada_em")
    private OffsetDateTime publicadaEm;

    @Column(name = "pronta_em")
    private OffsetDateTime prontaEm;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pronta_por_usuario_id")
    private Usuario prontaPor;

    @Column(name = "vigencia_inicio")
    private OffsetDateTime vigenciaInicio;

    @Column(name = "vigencia_fim")
    private OffsetDateTime vigenciaFim;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "fim_por_usuario_id")
    private Usuario fimPor;

    @Column(name = "motivo_fim", columnDefinition = "text")
    private String motivoFim;

    protected VersaoGovernanca() {
    }

    public VersaoGovernanca(DocumentoGovernanca documento, int numeroVersao, String conteudo,
            Usuario criadaPor, OffsetDateTime criadaEm) {
        this.documento = documento;
        this.numeroVersao = numeroVersao;
        this.conteudo = conteudo;
        this.status = StatusVersaoGovernanca.RASCUNHO;
        this.criadaPor = criadaPor;
        this.criadaEm = criadaEm;
    }

    public SituacaoVigencia situacaoEm(OffsetDateTime agora) {
        if (status == StatusVersaoGovernanca.RASCUNHO) {
            return SituacaoVigencia.RASCUNHO;
        }
        Instant inicio = vigenciaInicio.toInstant();
        Instant fim = vigenciaFim == null ? null : vigenciaFim.toInstant();
        if (fim != null && fim.equals(inicio)) {
            return SituacaoVigencia.CANCELADA;
        }
        Instant inst = agora.toInstant();
        if (inst.isBefore(inicio)) {
            return SituacaoVigencia.FUTURA;
        }
        if (fim != null && !inst.isBefore(fim)) {
            return SituacaoVigencia.ENCERRADA;
        }
        return SituacaoVigencia.VIGENTE;
    }

    public boolean ehVigenteEm(OffsetDateTime instante) {
        if (status != StatusVersaoGovernanca.PUBLICADA || vigenciaInicio == null) {
            return false;
        }
        Instant inicio = vigenciaInicio.toInstant();
        Instant fim = vigenciaFim == null ? null : vigenciaFim.toInstant();
        if (fim != null && fim.equals(inicio)) {
            return false;
        }
        Instant alvo = instante.toInstant();
        return !alvo.isBefore(inicio) && (fim == null || alvo.isBefore(fim));
    }

    public void atualizarConteudo(String novoConteudo) {
        if (!this.conteudo.equals(novoConteudo)) {
            this.conteudo = novoConteudo;
            this.prontaEm = null;
            this.prontaPor = null;
        }
    }

    public void marcarPronta(Usuario ator, OffsetDateTime agora) {
        this.prontaEm = agora;
        this.prontaPor = ator;
    }

    public void publicar(Usuario capitao, OffsetDateTime agora, OffsetDateTime inicioVigencia) {
        this.status = StatusVersaoGovernanca.PUBLICADA;
        this.aprovadaPor = capitao;
        this.aprovadaEm = agora;
        this.publicadaEm = agora;
        this.vigenciaInicio = inicioVigencia;
        this.vigenciaFim = null;
    }

    public void encerrarPorSubstituicao(OffsetDateTime fim) {
        this.vigenciaFim = fim;
    }

    public void restaurarVigenciaIndeterminada() {
        this.vigenciaFim = null;
    }

    public void encerrarSemSubstituta(Usuario capitao, OffsetDateTime fim, String motivo) {
        this.vigenciaFim = fim;
        this.fimPor = capitao;
        this.motivoFim = motivo;
    }

    public void cancelarEntradaEmVigor(Usuario capitao, String motivo) {
        this.vigenciaFim = this.vigenciaInicio;
        this.fimPor = capitao;
        this.motivoFim = motivo;
    }

    public Long getId() {
        return id;
    }

    public DocumentoGovernanca getDocumento() {
        return documento;
    }

    public int getNumeroVersao() {
        return numeroVersao;
    }

    public String getConteudo() {
        return conteudo;
    }

    public StatusVersaoGovernanca getStatus() {
        return status;
    }

    public Usuario getCriadaPor() {
        return criadaPor;
    }

    public OffsetDateTime getCriadaEm() {
        return criadaEm;
    }

    public Usuario getAprovadaPor() {
        return aprovadaPor;
    }

    public OffsetDateTime getAprovadaEm() {
        return aprovadaEm;
    }

    public OffsetDateTime getPublicadaEm() {
        return publicadaEm;
    }

    public OffsetDateTime getProntaEm() {
        return prontaEm;
    }

    public Usuario getProntaPor() {
        return prontaPor;
    }

    public OffsetDateTime getVigenciaInicio() {
        return vigenciaInicio;
    }

    public OffsetDateTime getVigenciaFim() {
        return vigenciaFim;
    }

    public Usuario getFimPor() {
        return fimPor;
    }

    public String getMotivoFim() {
        return motivoFim;
    }
}
