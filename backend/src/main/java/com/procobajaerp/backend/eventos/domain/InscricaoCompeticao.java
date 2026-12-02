package com.procobajaerp.backend.eventos.domain;

import java.time.LocalDate;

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

import com.procobajaerp.backend.equipe.domain.Usuario;

/** Inscrição de um integrante em uma Competição oficial da equipe. */
@Entity
@Table(name = "inscricoes_competicao")
public class InscricaoCompeticao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "competicao_evento_id", nullable = false)
    private CompeticaoDetalhe competicao;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Enumerated(EnumType.STRING)
    @Column(length = 60)
    private StatusInscricaoCompeticao status;

    @Column(name = "data_inscricao")
    private LocalDate dataInscricao;

    @Column(columnDefinition = "text")
    private String observacoes;

    protected InscricaoCompeticao() {
    }

    public InscricaoCompeticao(
            CompeticaoDetalhe competicao,
            Usuario usuario,
            StatusInscricaoCompeticao status,
            LocalDate dataInscricao,
            String observacoes) {
        this.competicao = competicao;
        this.usuario = usuario;
        this.status = status;
        this.dataInscricao = dataInscricao;
        this.observacoes = observacoes;
    }

    public void reabrir(StatusInscricaoCompeticao novoStatus, LocalDate novaData, String novasObservacoes) {
        this.status = novoStatus;
        this.dataInscricao = novaData;
        this.observacoes = novasObservacoes;
    }

    public void atualizar(StatusInscricaoCompeticao novoStatus, String novasObservacoes) {
        this.status = novoStatus;
        this.observacoes = novasObservacoes;
    }

    public boolean isAtiva() {
        return status == StatusInscricaoCompeticao.PENDENTE || status == StatusInscricaoCompeticao.CONFIRMADA;
    }

    public Long getId() {
        return id;
    }

    public CompeticaoDetalhe getCompeticao() {
        return competicao;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public StatusInscricaoCompeticao getStatus() {
        return status;
    }

    public LocalDate getDataInscricao() {
        return dataInscricao;
    }

    public String getObservacoes() {
        return observacoes;
    }
}
