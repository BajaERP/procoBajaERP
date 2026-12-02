package com.procobajaerp.backend.documentacao.service;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;

import org.springframework.stereotype.Component;

import com.procobajaerp.backend.shared.CalendarioConfig;

/** Relógio do módulo Documentação no fuso {@code America/Sao_Paulo}, testável de forma determinística. */
@Component
public class RelogioDocumentos {

    private volatile Clock relogioAtual = Clock.system(CalendarioConfig.FUSO_DA_EQUIPE);

    public OffsetDateTime agora() {
        return OffsetDateTime.ofInstant(relogioAtual.instant(), CalendarioConfig.FUSO_DA_EQUIPE);
    }

    public void fixar(Instant instante) {
        this.relogioAtual = Clock.fixed(instante, CalendarioConfig.FUSO_DA_EQUIPE);
    }

    public void fixar(OffsetDateTime instante) {
        fixar(instante.toInstant());
    }

    public void restaurar() {
        this.relogioAtual = Clock.system(CalendarioConfig.FUSO_DA_EQUIPE);
    }
}
