package com.procobajaerp.backend.documentacao.drive;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

import com.procobajaerp.backend.documentacao.service.RelogioDocumentos;

import tools.jackson.databind.json.JsonMapper;

/** Seleciona a implementação de {@link DriveArmazenamentoPort} conforme {@code procobaja.drive.modo}. */
@Configuration
@EnableConfigurationProperties(DriveProperties.class)
public class DriveConfig {

    @Bean
    @ConditionalOnProperty(name = "procobaja.drive.modo", havingValue = "google")
    public DriveArmazenamentoPort googleDriveAdapter(
            RestClient.Builder restClientBuilder,
            DriveProperties props,
            JsonMapper jsonMapper) {
        return new GoogleDriveHttpAdapter(restClientBuilder, props, jsonMapper);
    }

    @Bean
    @ConditionalOnProperty(name = "procobaja.drive.modo", havingValue = "memoria")
    public DriveEmMemoriaAdapter driveEmMemoriaAdapter(RelogioDocumentos relogio) {
        return new DriveEmMemoriaAdapter(relogio);
    }

    @Bean
    @ConditionalOnProperty(name = "procobaja.drive.modo", havingValue = "nao_configurado", matchIfMissing = true)
    public DriveArmazenamentoPort driveNaoConfiguradoAdapter() {
        return new DriveNaoConfiguradoAdapter();
    }
}
