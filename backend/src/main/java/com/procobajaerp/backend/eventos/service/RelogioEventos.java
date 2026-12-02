package com.procobajaerp.backend.eventos.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;

import org.springframework.stereotype.Component;

import com.procobajaerp.backend.shared.CalendarioConfig;

/** Relógio no fuso da equipe ({@code America/Sao_Paulo}) com suporte a fixação determinística nos testes. */
@Component
public class RelogioEventos {

    private volatile Clock relogioAtual = Clock.system(CalendarioConfig.FUSO_DA_EQUIPE);

    public OffsetDateTime agora() {
        return OffsetDateTime.ofInstant(relogioAtual.instant(), CalendarioConfig.FUSO_DA_EQUIPE);
    }

    public LocalDate hoje() {
        return LocalDate.ofInstant(relogioAtual.instant(), CalendarioConfig.FUSO_DA_EQUIPE);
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
