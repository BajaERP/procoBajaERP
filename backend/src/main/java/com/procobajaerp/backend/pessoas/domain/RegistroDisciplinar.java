package com.procobajaerp.backend.pessoas.domain;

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

import com.procobajaerp.backend.equipe.domain.Subsistema;
import com.procobajaerp.backend.equipe.domain.Usuario;

@Entity
@Table(name = "registros_disciplinares")
public class RegistroDisciplinar {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "subsistema_id")
    private Subsistema subsistema;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "registrado_por_usuario_id", nullable = false)
    private Usuario registradoPor;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(nullable = false, columnDefinition = "tipo_registro_pessoas")
    private TipoRegistroPessoas tipo;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "nivel_acesso", nullable = false, columnDefinition = "nivel_registro_pessoas")
    private NivelRegistroPessoas nivelAcesso;

    @Column(nullable = false, columnDefinition = "text")
    private String descricao;

    @Column(name = "data_ocorrencia", nullable = false)
    private LocalDate dataOcorrencia;

    @Column(name = "registrado_em", nullable = false)
    private OffsetDateTime registradoEm;

    @Column(name = "ocorrencia_origem_id")
    private Long ocorrenciaOrigemId;

    @Column(name = "texto_formal", columnDefinition = "text")
    private String textoFormal;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "encerrado_por_usuario_id")
    private Usuario encerradoPor;

    @Column(name = "encerrado_em")
    private OffsetDateTime encerradoEm;

    @Column(name = "motivo_encerramento", columnDefinition = "text")
    private String motivoEncerramento;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "comunicado_por_usuario_id")
    private Usuario comunicadoPor;

    @Column(name = "comunicado_em")
    private OffsetDateTime comunicadoEm;

    @Column(name = "ciencia_em")
    private OffsetDateTime cienciaEm;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "revogado_por_usuario_id")
    private Usuario revogadoPor;

    @Column(name = "revogado_em")
    private OffsetDateTime revogadoEm;

    @Column(name = "motivo_revogacao", columnDefinition = "text")
    private String motivoRevogacao;

    protected RegistroDisciplinar() {
    }

    public RegistroDisciplinar(Usuario usuario, Subsistema subsistema, Usuario registradoPor,
            TipoRegistroPessoas tipo, NivelRegistroPessoas nivelAcesso, String descricao,
            LocalDate dataOcorrencia, OffsetDateTime registradoEm, Long ocorrenciaOrigemId) {
        this.usuario = usuario;
        this.subsistema = subsistema;
        this.registradoPor = registradoPor;
        this.tipo = tipo;
        this.nivelAcesso = nivelAcesso;
        this.descricao = descricao;
        this.dataOcorrencia = dataOcorrencia;
        this.registradoEm = registradoEm;
        this.ocorrenciaOrigemId = ocorrenciaOrigemId;
    }

    public void atualizarDescricao(String novaDescricao) {
        this.descricao = novaDescricao;
    }

    public void encerrarOcorrencia(Usuario ator, OffsetDateTime agora, String motivo) {
        this.encerradoPor = ator;
        this.encerradoEm = agora;
        this.motivoEncerramento = motivo;
    }

    public void comunicarAdvertencia(Usuario ator, OffsetDateTime agora, String textoFormal) {
        this.textoFormal = textoFormal;
        this.comunicadoPor = ator;
        this.comunicadoEm = agora;
    }

    public void registrarCiencia(OffsetDateTime agora) {
        this.cienciaEm = agora;
    }

    public void revogarAdvertencia(Usuario ator, OffsetDateTime agora, String motivo) {
        this.revogadoPor = ator;
        this.revogadoEm = agora;
        this.motivoRevogacao = motivo;
    }

    public Long getId() {
        return id;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public Subsistema getSubsistema() {
        return subsistema;
    }

    public Usuario getRegistradoPor() {
        return registradoPor;
    }

    public TipoRegistroPessoas getTipo() {
        return tipo;
    }

    public NivelRegistroPessoas getNivelAcesso() {
        return nivelAcesso;
    }

    public String getDescricao() {
        return descricao;
    }

    public LocalDate getDataOcorrencia() {
        return dataOcorrencia;
    }

    public OffsetDateTime getRegistradoEm() {
        return registradoEm;
    }

    public Long getOcorrenciaOrigemId() {
        return ocorrenciaOrigemId;
    }

    public String getTextoFormal() {
        return textoFormal;
    }

    public Usuario getEncerradoPor() {
        return encerradoPor;
    }

    public OffsetDateTime getEncerradoEm() {
        return encerradoEm;
    }

    public String getMotivoEncerramento() {
        return motivoEncerramento;
    }

    public Usuario getComunicadoPor() {
        return comunicadoPor;
    }

    public OffsetDateTime getComunicadoEm() {
        return comunicadoEm;
    }

    public OffsetDateTime getCienciaEm() {
        return cienciaEm;
    }

    public Usuario getRevogadoPor() {
        return revogadoPor;
    }

    public OffsetDateTime getRevogadoEm() {
        return revogadoEm;
    }

    public String getMotivoRevogacao() {
        return motivoRevogacao;
    }
}
