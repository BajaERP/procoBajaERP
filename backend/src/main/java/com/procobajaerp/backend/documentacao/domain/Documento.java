package com.procobajaerp.backend.documentacao.domain;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.type.PostgreSQLEnumJdbcType;

import com.procobajaerp.backend.equipe.domain.Subsistema;
import com.procobajaerp.backend.equipe.domain.Usuario;

/**
 * Cadastro de metadados, classificação e vínculos de um Documento mantido no Google Drive ({@code documentos}).
 * Distingue {@code subsistemasAssociados} (temático) de {@code subsistemasAutorizados} (acesso restrito).
 */
@Entity
@Table(name = "documentos")
public class Documento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "drive_file_id", nullable = false, unique = true, length = 255)
    private String driveFileId;

    @Column(nullable = false, length = 255)
    private String nome;

    @Column(name = "mime_type", length = 180)
    private String mimeType;

    @Column(name = "tamanho_bytes")
    private Long tamanhoBytes;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "categoria_id", nullable = false)
    private CategoriaDocumento categoria;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(nullable = false, columnDefinition = "confidencialidade_documento")
    private ConfidencialidadeDocumento confidencialidade;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "enviado_por_usuario_id")
    private Usuario enviadoPor;

    @Column(name = "criado_no_drive_em")
    private OffsetDateTime criadoNoDriveEm;

    @Column(name = "cadastrado_no_erp_em", nullable = false, updatable = false)
    private OffsetDateTime cadastradoNoErpEm;

    @Column(name = "ultima_sincronizacao_em")
    private OffsetDateTime ultimaSincronizacaoEm;

    @Column(nullable = false)
    private boolean ativo = true;

    @Column(name = "restrito_a_subsistemas", nullable = false)
    private boolean restritoASubsistemas;

    @Column(name = "enviado_a_lixeira_em")
    private OffsetDateTime enviadoALixeiraEm;

    @ManyToMany
    @JoinTable(
            name = "documentos_subsistemas",
            joinColumns = @JoinColumn(name = "documento_id"),
            inverseJoinColumns = @JoinColumn(name = "subsistema_id"))
    private Set<Subsistema> subsistemasAssociados = new LinkedHashSet<>();

    @ManyToMany
    @JoinTable(
            name = "documentos_acessos_subsistemas",
            joinColumns = @JoinColumn(name = "documento_id"),
            inverseJoinColumns = @JoinColumn(name = "subsistema_id"))
    private Set<Subsistema> subsistemasAutorizados = new LinkedHashSet<>();

    protected Documento() {
    }

    public Documento(
            String driveFileId,
            String nome,
            String mimeType,
            Long tamanhoBytes,
            CategoriaDocumento categoria,
            ConfidencialidadeDocumento confidencialidade,
            boolean restritoASubsistemas,
            Usuario enviadoPor,
            OffsetDateTime criadoNoDriveEm,
            OffsetDateTime cadastradoNoErpEm,
            Collection<Subsistema> subsistemasAssociados,
            Collection<Subsistema> subsistemasAutorizados) {
        this.driveFileId = driveFileId;
        this.nome = nome;
        this.mimeType = mimeType;
        this.tamanhoBytes = tamanhoBytes;
        this.categoria = categoria;
        this.confidencialidade = confidencialidade;
        this.restritoASubsistemas = restritoASubsistemas;
        this.enviadoPor = enviadoPor;
        this.criadoNoDriveEm = criadoNoDriveEm;
        this.cadastradoNoErpEm = cadastradoNoErpEm;
        this.ultimaSincronizacaoEm = cadastradoNoErpEm;
        this.ativo = true;
        atualizarSubsistemasAssociados(subsistemasAssociados);
        atualizarSubsistemasAutorizados(subsistemasAutorizados);
    }

    public void alterarCategoria(CategoriaDocumento novaCategoria) {
        this.categoria = novaCategoria;
    }

    public void atualizarSubsistemasAssociados(Collection<Subsistema> novos) {
        this.subsistemasAssociados.clear();
        if (novos != null) {
            this.subsistemasAssociados.addAll(novos);
        }
    }

    public void atualizarSubsistemasAutorizados(Collection<Subsistema> novos) {
        this.subsistemasAutorizados.clear();
        if (novos != null) {
            this.subsistemasAutorizados.addAll(novos);
        }
    }

    public void reclassificar(
            ConfidencialidadeDocumento novaConfidencialidade,
            boolean restritoASubsistemas,
            Collection<Subsistema> subsistemasAutorizados) {
        this.confidencialidade = novaConfidencialidade;
        this.restritoASubsistemas = restritoASubsistemas;
        atualizarSubsistemasAutorizados(subsistemasAutorizados);
    }

    public void registrarNovaVersao(String mimeType, Long tamanhoBytes, OffsetDateTime sincronizadoEm) {
        if (mimeType != null) {
            this.mimeType = mimeType;
        }
        if (tamanhoBytes != null) {
            this.tamanhoBytes = tamanhoBytes;
        }
        this.ultimaSincronizacaoEm = sincronizadoEm;
    }

    public void registrarSincronizacao(OffsetDateTime sincronizadoEm) {
        this.ultimaSincronizacaoEm = sincronizadoEm;
    }

    public void enviarParaLixeira(OffsetDateTime quando) {
        this.ativo = false;
        this.enviadoALixeiraEm = quando;
    }

    public void restaurar(OffsetDateTime quando) {
        this.ativo = true;
        this.enviadoALixeiraEm = null;
        this.ultimaSincronizacaoEm = quando;
    }

    public boolean autorizaSubsistema(Long subsistemaId) {
        return subsistemaId != null && subsistemasAutorizados.stream().anyMatch(s -> s.getId().equals(subsistemaId));
    }

    public boolean associaSubsistema(Long subsistemaId) {
        return subsistemaId != null && subsistemasAssociados.stream().anyMatch(s -> s.getId().equals(subsistemaId));
    }

    public Long getId() {
        return id;
    }

    public String getDriveFileId() {
        return driveFileId;
    }

    public String getNome() {
        return nome;
    }

    public String getMimeType() {
        return mimeType;
    }

    public Long getTamanhoBytes() {
        return tamanhoBytes;
    }

    public CategoriaDocumento getCategoria() {
        return categoria;
    }

    public ConfidencialidadeDocumento getConfidencialidade() {
        return confidencialidade;
    }

    public Usuario getEnviadoPor() {
        return enviadoPor;
    }

    public OffsetDateTime getCriadoNoDriveEm() {
        return criadoNoDriveEm;
    }

    public OffsetDateTime getCadastradoNoErpEm() {
        return cadastradoNoErpEm;
    }

    public OffsetDateTime getUltimaSincronizacaoEm() {
        return ultimaSincronizacaoEm;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public boolean isRestritoASubsistemas() {
        return restritoASubsistemas;
    }

    public OffsetDateTime getEnviadoALixeiraEm() {
        return enviadoALixeiraEm;
    }

    public Set<Subsistema> getSubsistemasAssociados() {
        return subsistemasAssociados;
    }

    public Set<Subsistema> getSubsistemasAutorizados() {
        return subsistemasAutorizados;
    }
}
