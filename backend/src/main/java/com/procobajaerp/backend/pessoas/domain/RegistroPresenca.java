package com.procobajaerp.backend.pessoas.domain;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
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
@Table(name = "registros_presenca")
public class RegistroPresenca {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "subsistema_id")
    private Subsistema subsistema;

    @Column(name = "data_registro", nullable = false)
    private LocalDate dataRegistro;

    @Column(nullable = false, length = 50)
    private String turno;

    @Column(name = "hora_inicio")
    private LocalTime horaInicio;

    @Column(name = "hora_fim")
    private LocalTime horaFim;

    @Column(name = "data_saida")
    private LocalDate dataSaida;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(nullable = false, columnDefinition = "situacao_presenca")
    private SituacaoPresenca situacao;

    @Column(columnDefinition = "text")
    private String justificativa;

    @Column(columnDefinition = "text")
    private String observacoes;

    @Column(name = "vinculo_em_revisao", nullable = false)
    private boolean vinculoEmRevisao;

    @Column(name = "motivo_confirmacao_vinculo", columnDefinition = "text")
    private String motivoConfirmacaoVinculo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "registrado_por_usuario_id", nullable = false)
    private Usuario registradoPor;

    @Column(name = "registrado_em", nullable = false, updatable = false)
    private OffsetDateTime registradoEm;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "validado_por_usuario_id")
    private Usuario validadoPor;

    @Column(name = "validado_em")
    private OffsetDateTime validadoEm;

    protected RegistroPresenca() {
    }

    public RegistroPresenca(Usuario usuario, Subsistema subsistema, LocalDate dataRegistro, String turno,
            LocalTime horaInicio, LocalTime horaFim, LocalDate dataSaida, SituacaoPresenca situacao,
            String justificativa, String observacoes, boolean vinculoEmRevisao, String motivoConfirmacaoVinculo,
            Usuario registradoPor, OffsetDateTime registradoEm) {
        this.usuario = usuario;
        this.subsistema = subsistema;
        this.dataRegistro = dataRegistro;
        this.turno = turno;
        this.horaInicio = horaInicio;
        this.horaFim = horaFim;
        this.dataSaida = dataSaida;
        this.situacao = situacao;
        this.justificativa = justificativa;
        this.observacoes = observacoes;
        this.vinculoEmRevisao = vinculoEmRevisao;
        this.motivoConfirmacaoVinculo = motivoConfirmacaoVinculo;
        this.registradoPor = registradoPor;
        this.registradoEm = registradoEm;
    }

    public void atualizarDados(SituacaoPresenca situacao, LocalTime horaInicio, LocalTime horaFim, LocalDate dataSaida,
            String justificativa, String observacoes) {
        this.situacao = situacao;
        this.horaInicio = horaInicio;
        this.horaFim = horaFim;
        this.dataSaida = dataSaida;
        this.justificativa = justificativa;
        this.observacoes = observacoes;
    }

    public void confirmarVinculo(Subsistema subsistema, String motivo) {
        this.subsistema = subsistema;
        this.vinculoEmRevisao = false;
        this.motivoConfirmacaoVinculo = motivo;
    }

    public void validar(Usuario validador, OffsetDateTime agora, String observacao) {
        this.validadoPor = validador;
        this.validadoEm = agora;
        if (observacao != null) {
            this.observacoes = observacao;
        }
    }

    public void limparValidacao() {
        this.validadoPor = null;
        this.validadoEm = null;
    }

    public boolean isValidado() {
        return validadoEm != null;
    }

    public LocalDateTime inicioTimestamp() {
        return horaInicio == null ? null : dataRegistro.atTime(horaInicio);
    }

    public LocalDateTime fimTimestamp() {
        return horaFim == null || dataSaida == null ? null : dataSaida.atTime(horaFim);
    }

    public long duracaoMinutos() {
        if (situacao != SituacaoPresenca.PRESENTE || horaInicio == null || horaFim == null || dataSaida == null) {
            return 0L;
        }
        return Duration.between(inicioTimestamp(), fimTimestamp()).toMinutes();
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

    public LocalDate getDataRegistro() {
        return dataRegistro;
    }

    public String getTurno() {
        return turno;
    }

    public LocalTime getHoraInicio() {
        return horaInicio;
    }

    public LocalTime getHoraFim() {
        return horaFim;
    }

    public LocalDate getDataSaida() {
        return dataSaida;
    }

    public SituacaoPresenca getSituacao() {
        return situacao;
    }

    public String getJustificativa() {
        return justificativa;
    }

    public String getObservacoes() {
        return observacoes;
    }

    public boolean isVinculoEmRevisao() {
        return vinculoEmRevisao;
    }

    public String getMotivoConfirmacaoVinculo() {
        return motivoConfirmacaoVinculo;
    }

    public Usuario getRegistradoPor() {
        return registradoPor;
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
}
