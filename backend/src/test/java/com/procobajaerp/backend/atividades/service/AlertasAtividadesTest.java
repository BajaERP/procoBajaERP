package com.procobajaerp.backend.atividades.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import com.procobajaerp.backend.atividades.domain.Sprint;
import com.procobajaerp.backend.atividades.dto.AlertasSprintResumo;
import com.procobajaerp.backend.shared.CalendarioConfig;

/** Fronteiras de data dos alertas de Sprint, sem banco (#157). */
class AlertasAtividadesTest {

    private static Sprint emAndamento(LocalDate inicio, LocalDate fim) {
        Sprint sprint = new Sprint("Sprint", null, inicio, fim, null, OffsetDateTime.now());
        sprint.iniciar(null, OffsetDateTime.now());
        return sprint;
    }

    @Test
    void sprintDeQuinzeDiasEntraNaSegundaMetadeNoDiaOito() {
        Sprint sprint = emAndamento(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 15));

        AlertasSprintResumo dia7 = AlertasAtividades.daSprint(sprint, LocalDate.of(2026, 11, 7));
        AlertasSprintResumo dia8 = AlertasAtividades.daSprint(sprint, LocalDate.of(2026, 11, 8));

        assertThat(dia7.dataInicioAlertaPoucoProgresso()).isEqualTo(LocalDate.of(2026, 11, 8));
        assertThat(dia7.segundaMetadeAtingida()).isFalse();
        assertThat(dia8.segundaMetadeAtingida()).isTrue();
    }

    @Test
    void sprintDeQuatorzeDiasTambemEntraNaSegundaMetadeNoDiaOito() {
        Sprint sprint = emAndamento(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 14));

        assertThat(AlertasAtividades.daSprint(sprint, LocalDate.of(2026, 11, 7)).segundaMetadeAtingida()).isFalse();
        assertThat(AlertasAtividades.daSprint(sprint, LocalDate.of(2026, 11, 8)).segundaMetadeAtingida()).isTrue();
    }

    @Test
    void dataFinalSoSinalizaAPartirDoUltimoDia() {
        Sprint sprint = emAndamento(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 15));

        assertThat(AlertasAtividades.daSprint(sprint, LocalDate.of(2026, 11, 14)).dataFinalAtingida()).isFalse();
        assertThat(AlertasAtividades.daSprint(sprint, LocalDate.of(2026, 11, 15)).dataFinalAtingida()).isTrue();
        // A Sprint não encerra sozinha: depois do fim continua sinalizando até a confirmação manual.
        assertThat(AlertasAtividades.daSprint(sprint, LocalDate.of(2026, 11, 20)).dataFinalAtingida()).isTrue();
    }

    @Test
    void sprintPlanejadaNaoSinalizaNada() {
        Sprint planejada = new Sprint("Futura", null, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 15), null,
                OffsetDateTime.now());

        AlertasSprintResumo alertas = AlertasAtividades.daSprint(planejada, LocalDate.of(2026, 11, 15));

        assertThat(alertas.segundaMetadeAtingida()).isFalse();
        assertThat(alertas.dataFinalAtingida()).isFalse();
    }

    @Test
    void hojeEhADataCivilDeBrasiliaMesmoComRelogioEmUtc() {
        Clock utcAntesDaMeiaNoite = Clock.fixed(Instant.parse("2026-11-08T02:59:59Z"), ZoneOffset.UTC);
        Clock utcNaMeiaNoite = Clock.fixed(Instant.parse("2026-11-08T03:00:00Z"), ZoneOffset.UTC);

        assertThat(CalendarioConfig.hoje(utcAntesDaMeiaNoite)).isEqualTo(LocalDate.of(2026, 11, 7));
        assertThat(CalendarioConfig.hoje(utcNaMeiaNoite)).isEqualTo(LocalDate.of(2026, 11, 8));
    }
}
