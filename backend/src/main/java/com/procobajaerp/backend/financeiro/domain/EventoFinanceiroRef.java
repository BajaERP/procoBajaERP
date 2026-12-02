package com.procobajaerp.backend.financeiro.domain;

import java.time.OffsetDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.type.PostgreSQLEnumJdbcType;

/** Visão somente leitura da tabela {@code eventos} para referência em Solicitações e registros financeiros. */
@Entity
@Immutable
@Table(name = "eventos")
public class EventoFinanceiroRef {

    @Id
    private Long id;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(nullable = false, columnDefinition = "tipo_evento")
    private TipoEventoRef tipo;

    @Column(nullable = false, length = 200)
    private String nome;

    @Column(name = "inicio_em", nullable = false)
    private OffsetDateTime inicioEm;

    protected EventoFinanceiroRef() {
    }

    public Long getId() {
        return id;
    }

    public TipoEventoRef getTipo() {
        return tipo;
    }

    public String getNome() {
        return nome;
    }

    public OffsetDateTime getInicioEm() {
        return inicioEm;
    }
}
