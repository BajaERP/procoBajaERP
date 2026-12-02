package com.procobajaerp.backend.pessoas.domain;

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

@Entity
@Table(name = "historico_registros_presenca")
public class HistoricoRegistroPresenca {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "registro_presenca_id", nullable = false)
    private Long registroPresencaId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "alterado_por_usuario_id", nullable = false)
    private Usuario alteradoPor;

    @Column(nullable = false, length = 60)
    private String acao;

    @Column(name = "dados_anteriores", columnDefinition = "jsonb")
    @ColumnTransformer(write = "?::jsonb")
    private String dadosAnteriores;

    @Column(name = "dados_novos", columnDefinition = "jsonb")
    @ColumnTransformer(write = "?::jsonb")
    private String dadosNovos;

    @Column(columnDefinition = "text")
    private String motivo;

    @Column(name = "alterado_em", nullable = false, updatable = false)
    private OffsetDateTime alteradoEm;

    protected HistoricoRegistroPresenca() {
    }

    public HistoricoRegistroPresenca(Long registroPresencaId, Usuario alteradoPor, String acao,
            String dadosAnteriores, String dadosNovos, String motivo, OffsetDateTime alteradoEm) {
        this.registroPresencaId = registroPresencaId;
        this.alteradoPor = alteradoPor;
        this.acao = acao;
        this.dadosAnteriores = dadosAnteriores;
        this.dadosNovos = dadosNovos;
        this.motivo = motivo;
        this.alteradoEm = alteradoEm;
    }

    public Long getId() {
        return id;
    }

    public Long getRegistroPresencaId() {
        return registroPresencaId;
    }

    public Usuario getAlteradoPor() {
        return alteradoPor;
    }

    public String getAcao() {
        return acao;
    }

    public String getDadosAnteriores() {
        return dadosAnteriores;
    }

    public String getDadosNovos() {
        return dadosNovos;
    }

    public String getMotivo() {
        return motivo;
    }

    public OffsetDateTime getAlteradoEm() {
        return alteradoEm;
    }
}
