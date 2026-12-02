package com.procobajaerp.backend.pessoas.domain;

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
@Table(name = "participacoes_eventos")
public class ParticipacaoEvento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "evento_id", nullable = false)
    private Long eventoId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(nullable = false, columnDefinition = "situacao_participacao")
    private SituacaoParticipacao situacao;

    @Column(columnDefinition = "text")
    private String justificativa;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "registrada_por_usuario_id", nullable = false)
    private Usuario registradaPor;

    @Column(name = "registrada_em", nullable = false)
    private OffsetDateTime registradaEm;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "validado_por_usuario_id")
    private Usuario validadoPor;

    @Column(name = "validado_em")
    private OffsetDateTime validadoEm;

    protected ParticipacaoEvento() {
    }

    public ParticipacaoEvento(Long eventoId, Usuario usuario, SituacaoParticipacao situacao,
            String justificativa, Usuario registradaPor, OffsetDateTime registradaEm) {
        this.eventoId = eventoId;
        this.usuario = usuario;
        this.situacao = situacao;
        this.justificativa = justificativa;
        this.registradaPor = registradaPor;
        this.registradaEm = registradaEm;
    }

    public boolean isPrevista() {
        return situacao == SituacaoParticipacao.PREVISTA;
    }

    public boolean isValidada() {
        return validadoEm != null;
    }

    public void registrarChamada(SituacaoParticipacao situacao, String justificativa, Usuario registradaPor,
            OffsetDateTime registradaEm) {
        this.situacao = situacao;
        this.justificativa = justificativa;
        this.registradaPor = registradaPor;
        this.registradaEm = registradaEm;
    }

    public void validar(Usuario validador, OffsetDateTime agora) {
        this.validadoPor = validador;
        this.validadoEm = agora;
    }

    public void corrigirPosValidacao(SituacaoParticipacao situacao, String justificativa) {
        this.situacao = situacao;
        this.justificativa = justificativa;
        this.validadoPor = null;
        this.validadoEm = null;
    }

    public Long getId() {
        return id;
    }

    public Long getEventoId() {
        return eventoId;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public SituacaoParticipacao getSituacao() {
        return situacao;
    }

    public String getJustificativa() {
        return justificativa;
    }

    public Usuario getRegistradaPor() {
        return registradaPor;
    }

    public OffsetDateTime getRegistradaEm() {
        return registradaEm;
    }

    public Usuario getValidadoPor() {
        return validadoPor;
    }

    public OffsetDateTime getValidadoEm() {
        return validadoEm;
    }
}
