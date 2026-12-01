package com.procobajaerp.backend.shared;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Relógio da aplicação. As regras que dependem do dia (alertas de Sprint e de prazo) usam sempre a data civil de
 * Brasília, e o relógio é um bean para que os testes possam fixar o instante.
 */
@Configuration
public class CalendarioConfig {

    public static final ZoneId FUSO_DA_EQUIPE = ZoneId.of("America/Sao_Paulo");

    @Bean
    public Clock relogio() {
        return Clock.system(FUSO_DA_EQUIPE);
    }

    /** Data civil corrente em {@code America/Sao_Paulo}, qualquer que seja o fuso do relógio recebido. */
    public static LocalDate hoje(Clock relogio) {
        return LocalDate.ofInstant(relogio.instant(), FUSO_DA_EQUIPE);
    }
}
