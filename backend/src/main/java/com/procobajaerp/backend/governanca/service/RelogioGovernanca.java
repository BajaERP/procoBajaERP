package com.procobajaerp.backend.governanca.service;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.stereotype.Component;

/** Relógio de referência do módulo Governança, permitindo simular datas de vigência em testes sem alterar produção. */
@Component
public class RelogioGovernanca {

    private final AtomicReference<OffsetDateTime> fixo = new AtomicReference<>();

    public OffsetDateTime agora() {
        OffsetDateTime simulado = fixo.get();
        return simulado != null ? simulado : OffsetDateTime.now(ZoneOffset.UTC);
    }

    public void fixar(OffsetDateTime instante) {
        fixo.set(instante);
    }

    public void restaurar() {
        fixo.set(null);
    }
}
