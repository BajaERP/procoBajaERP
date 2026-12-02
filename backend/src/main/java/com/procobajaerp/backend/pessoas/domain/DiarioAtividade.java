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

import com.procobajaerp.backend.equipe.domain.Usuario;

@Entity
@Table(name = "diarios_atividades")
public class DiarioAtividade {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(name = "data_atividade", nullable = false)
    private LocalDate dataAtividade;

    @Column(nullable = false, columnDefinition = "text")
    private String descricao;

    @Column(name = "registrado_em", nullable = false)
    private OffsetDateTime registradoEm;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "validado_por_usuario_id")
    private Usuario validadoPor;

    @Column(name = "validado_em")
    private OffsetDateTime validadoEm;

    @Column(name = "observacao_validacao", columnDefinition = "text")
    private String observacaoValidacao;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(nullable = false, columnDefinition = "status_diario")
    private StatusDiario status;

    @Column(name = "enviado_em")
    private OffsetDateTime enviadoEm;

    protected DiarioAtividade() {
    }

    public DiarioAtividade(Usuario usuario, LocalDate dataAtividade, String descricao, OffsetDateTime registradoEm) {
        this.usuario = usuario;
        this.dataAtividade = dataAtividade;
        this.descricao = descricao;
        this.registradoEm = registradoEm;
        this.status = StatusDiario.RASCUNHO;
    }

    public void atualizarDescricao(String descricao) {
        this.descricao = descricao;
    }

    public void enviar(OffsetDateTime agora) {
        this.status = StatusDiario.AGUARDANDO_VALIDACAO;
        this.enviadoEm = agora;
        this.validadoPor = null;
        this.validadoEm = null;
    }

    public void validar(Usuario validador, OffsetDateTime agora, String comentario) {
        this.status = StatusDiario.VALIDADO;
        this.validadoPor = validador;
        this.validadoEm = agora;
        this.observacaoValidacao = comentario;
    }

    public void devolver(String motivo) {
        this.status = StatusDiario.DEVOLVIDO;
        this.validadoPor = null;
        this.validadoEm = null;
        this.observacaoValidacao = motivo;
    }

    public void reabrir(String motivo) {
        this.status = StatusDiario.REABERTO;
        this.validadoPor = null;
        this.validadoEm = null;
        this.observacaoValidacao = motivo;
    }

    public Long getId() {
        return id;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public LocalDate getDataAtividade() {
        return dataAtividade;
    }

    public String getDescricao() {
        return descricao;
    }

    public OffsetDateTime getRegistradoEm() {
        return registradoEm;
    }

    public Usuario getValidadoPor() {
        return validadoPor;
    }

    public OffsetDateTime getValidadoEm() {
        return validadoEm;
    }

    public String getObservacaoValidacao() {
        return observacaoValidacao;
    }

    public StatusDiario getStatus() {
        return status;
    }

    public OffsetDateTime getEnviadoEm() {
        return enviadoEm;
    }
}
