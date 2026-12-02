package com.procobajaerp.backend.documentacao.drive;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuração do adaptador de Google Drive compartilhado. Credenciais e IDs ficam fora do código-fonte.
 */
@ConfigurationProperties(prefix = "procobaja.drive")
public class DriveProperties {

    private String modo = "nao_configurado";
    private String baseUrl = "https://www.googleapis.com";
    private String sharedDriveId = "";
    private String pastaComumId = "";
    private String pastaAdminConfidencialId = "";
    private String pastaFinanceiroConfidencialId = "";
    private String tokenAcesso = "";

    public String getModo() {
        return modo;
    }

    public void setModo(String modo) {
        this.modo = modo;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getSharedDriveId() {
        return sharedDriveId;
    }

    public void setSharedDriveId(String sharedDriveId) {
        this.sharedDriveId = sharedDriveId;
    }

    public String getPastaComumId() {
        return pastaComumId;
    }

    public void setPastaComumId(String pastaComumId) {
        this.pastaComumId = pastaComumId;
    }

    public String getPastaAdminConfidencialId() {
        return pastaAdminConfidencialId;
    }

    public void setPastaAdminConfidencialId(String pastaAdminConfidencialId) {
        this.pastaAdminConfidencialId = pastaAdminConfidencialId;
    }

    public String getPastaFinanceiroConfidencialId() {
        return pastaFinanceiroConfidencialId;
    }

    public void setPastaFinanceiroConfidencialId(String pastaFinanceiroConfidencialId) {
        this.pastaFinanceiroConfidencialId = pastaFinanceiroConfidencialId;
    }

    public String getTokenAcesso() {
        return tokenAcesso;
    }

    public void setTokenAcesso(String tokenAcesso) {
        this.tokenAcesso = tokenAcesso;
    }
}
