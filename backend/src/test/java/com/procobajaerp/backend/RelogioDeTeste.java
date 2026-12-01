package com.procobajaerp.backend;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

/** Relógio que o teste pode ajustar para simular datas e a virada da meia-noite. */
public class RelogioDeTeste extends Clock {

    private final ZoneId zona;
    private volatile Instant agora;

    public RelogioDeTeste(Instant inicial, ZoneId zona) {
        this.agora = inicial;
        this.zona = zona;
    }

    public void ajustar(String instanteIso) {
        this.agora = Instant.parse(instanteIso);
    }

    @Override
    public ZoneId getZone() {
        return zona;
    }

    @Override
    public Clock withZone(ZoneId outraZona) {
        return new RelogioDeTeste(agora, outraZona);
    }

    @Override
    public Instant instant() {
        return agora;
    }
}
