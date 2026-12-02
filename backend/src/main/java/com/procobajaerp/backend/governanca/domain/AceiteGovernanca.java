package com.procobajaerp.backend.governanca.domain;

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

import com.procobajaerp.backend.equipe.domain.Usuario;

@Entity
@Table(name = "aceites_governanca")
public class AceiteGovernanca {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "versao_governanca_id", nullable = false)
    private VersaoGovernanca versao;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(name = "ciencia_em")
    private OffsetDateTime cienciaEm;

    @Column(name = "aceite_em")
    private OffsetDateTime aceiteEm;

    @Column(name = "atribuida_em")
    private OffsetDateTime atribuidaEm;

    protected AceiteGovernanca() {
    }

    public AceiteGovernanca(VersaoGovernanca versao, Usuario usuario, OffsetDateTime atribuidaEm) {
        this.versao = versao;
        this.usuario = usuario;
        this.atribuidaEm = atribuidaEm;
    }

    public void registrarCiencia(OffsetDateTime agora) {
        if (this.cienciaEm == null) {
            this.cienciaEm = normalizarContraAtribuicao(agora);
        }
    }

    public void registrarAceite(OffsetDateTime agora) {
        OffsetDateTime instante = normalizarContraAtribuicao(agora);
        if (this.cienciaEm == null) {
            this.cienciaEm = instante;
        }
        if (this.aceiteEm == null) {
            this.aceiteEm = instante;
        }
    }

    private OffsetDateTime normalizarContraAtribuicao(OffsetDateTime agora) {
        if (atribuidaEm != null && agora.toInstant().isBefore(atribuidaEm.toInstant())) {
            return atribuidaEm;
        }
        return agora;
    }

    public Long getId() {
        return id;
    }

    public VersaoGovernanca getVersao() {
        return versao;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public OffsetDateTime getCienciaEm() {
        return cienciaEm;
    }

    public OffsetDateTime getAceiteEm() {
        return aceiteEm;
    }

    public OffsetDateTime getAtribuidaEm() {
        return atribuidaEm;
    }
}
