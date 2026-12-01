package com.procobajaerp.backend.atividades.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import com.jayway.jsonpath.JsonPath;
import com.procobajaerp.backend.TesteDeIntegracao;
import com.procobajaerp.backend.equipe.domain.Perfil;

class EncerramentoSprintControllerTest extends TesteDeIntegracao {

    private long capitao;
    private long chassi;
    private long freios;
    private long motorInativo;
    private long gestor;
    private long gestorFinanceiro;
    private long membroChassi;
    private long membroFreios;
    private long orientador;

    @BeforeEach
    void cenarioBase() {
        capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        chassi = subsistemaComLider("Chassi", "liderchassi");
        freios = subsistemaComLider("Freios", "liderfreios");
        motorInativo = subsistema("Motor");
        gestor = usuario("gestor", Perfil.GESTOR, chassi);
        gestorFinanceiro = usuario("gestor-fin", Perfil.GESTOR, chassi);
        gestorFinanceiro(gestorFinanceiro, capitao);
        membroChassi = usuario("membro-chassi", Perfil.MEMBRO, chassi);
        membroFreios = usuario("membro-freios", Perfil.MEMBRO, freios);
        orientador = usuario("orientador", Perfil.ORIENTADOR, null);
    }

    @Test
    void retiradaParaBacklogEParaSprintFuturaPreservaEstadoEPrazoEValidaErros() throws Exception {
        long s1 = criarSprint("Sprint 1", "2026-12-01", "2026-12-15");
        long s2 = criarSprint("Sprint 2", "2026-12-16", "2026-12-30");
        long encerrada = inserirSprintEncerrada("Sprint 0", LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 15));
        iniciarSprint(s1);

        long atvBacklog = criarAtividade("Suporte lateral", "2026-12-10", chassi, membroChassi);
        long atvTransf = criarAtividade("Sensor de rotação", "2026-12-08", freios, membroFreios);
        long atvConcluida = criarAtividade("Pedal de freio", "2026-12-09", freios, membroFreios);
        long atvSemAlocacao = criarAtividade("Fora da sprint", "2026-12-12", chassi, membroChassi);

        alocar(s1, atvBacklog);
        alocar(s1, atvTransf);
        alocar(s1, atvConcluida);

        alterarStatus(atvBacklog, "EM_ANDAMENTO");
        alterarStatus(atvBacklog, "PAUSADA");
        alterarStatus(atvTransf, "EM_ANDAMENTO");
        alterarStatus(atvConcluida, "EM_ANDAMENTO");
        alterarStatus(atvConcluida, "CONCLUIDA");

        mvc.perform(json(post("/api/sprints/{id}/alocacoes/{atv}/retirada", s1, atvConcluida), """
                {"motivo":"Já finalizada","destino":{"tipo":"BACKLOG"}}
                """).session(login("gestor")))
                .andExpect(status().isConflict());

        mvc.perform(json(post("/api/sprints/{id}/alocacoes/{atv}/retirada", s1, atvSemAlocacao), """
                {"motivo":"Não alocada","destino":{"tipo":"BACKLOG"}}
                """).session(login("gestor")))
                .andExpect(status().isNotFound());

        mvc.perform(json(post("/api/sprints/{id}/alocacoes/{atv}/retirada", s1, atvBacklog), """
                {"motivo":"   ","destino":{"tipo":"BACKLOG"}}
                """).session(login("gestor")))
                .andExpect(status().isBadRequest());

        mvc.perform(json(post("/api/sprints/{id}/alocacoes/{atv}/retirada", s1, atvBacklog), """
                {"motivo":"Destino errado","destino":{"tipo":"SPRINT","sprintId":%d}}
                """.formatted(encerrada)).session(login("gestor")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.erros['destino.sprintId']").exists());

        mvc.perform(json(post("/api/sprints/{id}/alocacoes/{atv}/retirada", s1, atvBacklog), """
                {"motivo":"Mesma sprint","destino":{"tipo":"SPRINT","sprintId":%d}}
                """.formatted(s1)).session(login("gestor")))
                .andExpect(status().isUnprocessableContent());

        mvc.perform(json(post("/api/sprints/{id}/alocacoes/{atv}/retirada", s1, atvBacklog), """
                {"motivo":"Falta de material","destino":{"tipo":"BACKLOG"}}
                """).session(login("gestor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alocacaoEncerrada.desfecho").value("RETIRADA"))
                .andExpect(jsonPath("$.alocacaoEncerrada.estadoNoEncerramento").doesNotExist())
                .andExpect(jsonPath("$.alocacaoEncerrada.estadoAtual").value("PAUSADA"))
                .andExpect(jsonPath("$.alocacaoEncerrada.encerradaPor.id").value((int) gestor))
                .andExpect(jsonPath("$.alocacaoEncerrada.motivo").value("Falta de material"))
                .andExpect(jsonPath("$.alocacaoEncerrada.destino.tipo").value("BACKLOG"))
                .andExpect(jsonPath("$.novaAlocacao").doesNotExist())
                .andExpect(jsonPath("$.atividade.status").value("PAUSADA"))
                .andExpect(jsonPath("$.atividade.prazo").value("2026-12-10"));

        mvc.perform(get("/api/atividades/backlog").session(login("gestor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(hasItem((int) atvBacklog)));

        mvc.perform(json(post("/api/sprints/{id}/alocacoes/{atv}/retirada", s1, atvTransf), """
                {"motivo":"Priorizar na próxima sprint","destino":{"tipo":"SPRINT","sprintId":%d}}
                """.formatted(s2)).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alocacaoEncerrada.desfecho").value("RETIRADA"))
                .andExpect(jsonPath("$.alocacaoEncerrada.destino.tipo").value("SPRINT"))
                .andExpect(jsonPath("$.alocacaoEncerrada.destino.sprint.id").value((int) s2))
                .andExpect(jsonPath("$.novaAlocacao.origem").value("TRANSFERENCIA"))
                .andExpect(jsonPath("$.novaAlocacao.sprint.id").value((int) s2))
                .andExpect(jsonPath("$.atividade.status").value("EM_ANDAMENTO"))
                .andExpect(jsonPath("$.atividade.prazo").value("2026-12-08"))
                .andExpect(jsonPath("$.atividade.quantidadeTransferencias").value(1));

        mvc.perform(get("/api/atividades/backlog").session(login("gestor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(not(hasItem((int) atvTransf))));

        mvc.perform(get("/api/sprints/{id}/resultado", s1).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumo.retiradas").value(2))
                .andExpect(jsonPath("$.resumo.naoConcluidas").value(0))
                .andExpect(jsonPath("$.retiradas", hasSize(2)))
                .andExpect(jsonPath("$.naoConcluidas", hasSize(0)));
    }

    @Test
    void encerramentoComDestinosMistosCadeiaDeTransferenciasEAjusteDePrazo() throws Exception {
        long s1 = criarSprint("Sprint 1", "2026-12-01", "2026-12-15");
        long s2 = criarSprint("Sprint 2", "2026-12-16", "2026-12-30");
        long s3 = criarSprint("Sprint 3", "2027-01-01", "2027-01-15");
        iniciarSprint(s1);

        long atvConcluida = criarAtividade("Gabarito soldado", "2026-12-05", chassi, membroChassi);
        long atvParaBacklog = criarAtividade("Pintura do chassi", "2026-12-06", chassi, membroChassi);
        long atvTransfMesmoPrazo = criarAtividade("Calibração freio", "2026-12-04", freios, membroFreios);
        long atvTransfNovoPrazo = criarAtividade("Montagem elétrica", "2026-12-05", freios, membroFreios);
        long atvRetiradaAntes = criarAtividade("Revisão manual", "2026-12-07", chassi, membroChassi);

        alocar(s1, atvConcluida);
        alocar(s1, atvParaBacklog);
        alocar(s1, atvTransfMesmoPrazo);
        alocar(s1, atvTransfNovoPrazo);
        alocar(s1, atvRetiradaAntes);

        alterarStatus(atvConcluida, "EM_ANDAMENTO");
        alterarStatus(atvConcluida, "CONCLUIDA");
        alterarStatus(atvParaBacklog, "EM_ANDAMENTO");
        alterarStatus(atvParaBacklog, "PAUSADA");
        alterarStatus(atvTransfMesmoPrazo, "EM_ANDAMENTO");

        mvc.perform(json(post("/api/sprints/{id}/alocacoes/{atv}/retirada", s1, atvRetiradaAntes), """
                {"motivo":"Bloqueio externo","destino":{"tipo":"BACKLOG"}}
                """).session(login("gestor")))
                .andExpect(status().isOk());

        mvc.perform(json(post("/api/sprints/{id}/encerramento", s1), """
                {
                  "confirmacao":true,
                  "destinosPendencias":[
                    {"atividadeId":%d,"destino":{"tipo":"BACKLOG"}},
                    {"atividadeId":%d,"destino":{"tipo":"SPRINT","sprintId":%d}},
                    {"atividadeId":%d,"destino":{"tipo":"SPRINT","sprintId":%d},"novoPrazo":"2026-12-22"}
                  ]
                }
                """.formatted(atvParaBacklog, atvTransfMesmoPrazo, s2, atvTransfNovoPrazo, s2))
                        .session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprint.situacao").value("ENCERRADA"))
                .andExpect(jsonPath("$.resumo.totalPassagens").value(5))
                .andExpect(jsonPath("$.resumo.concluidas").value(1))
                .andExpect(jsonPath("$.resumo.naoConcluidas").value(3))
                .andExpect(jsonPath("$.resumo.retiradas").value(1))
                .andExpect(jsonPath("$.resumo.emAberto").value(0))
                .andExpect(jsonPath("$.concluidas[0].atividadeId").value((int) atvConcluida))
                .andExpect(jsonPath("$.concluidas[0].desfecho").value("CONCLUIDA"))
                .andExpect(jsonPath("$.retiradas[0].atividadeId").value((int) atvRetiradaAntes))
                .andExpect(jsonPath("$.retiradas[0].desfecho").value("RETIRADA"));

        mvc.perform(get("/api/atividades/backlog").session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(hasItem((int) atvParaBacklog)))
                .andExpect(jsonPath("$[*].id").value(not(hasItem((int) atvTransfMesmoPrazo))));

        mvc.perform(get("/api/atividades/{id}", atvTransfMesmoPrazo).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EM_ANDAMENTO"))
                .andExpect(jsonPath("$.prazo").value("2026-12-04"))
                .andExpect(jsonPath("$.alocacaoAtual.origem").value("TRANSFERENCIA"))
                .andExpect(jsonPath("$.alocacaoAtual.sprint.id").value((int) s2))
                .andExpect(jsonPath("$.quantidadeTransferencias").value(1));

        mvc.perform(get("/api/atividades/{id}/historico", atvTransfMesmoPrazo).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.planejamento", hasSize(0)));

        mvc.perform(get("/api/atividades/{id}/historico", atvTransfNovoPrazo).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.planejamento", hasSize(1)))
                .andExpect(jsonPath("$.planejamento[0].dadosAnteriores.prazo").value("2026-12-05"))
                .andExpect(jsonPath("$.planejamento[0].dadosNovos.prazo").value("2026-12-22"));

        iniciarSprint(s2);
        mvc.perform(json(post("/api/sprints/{id}/encerramento", s2), """
                {
                  "confirmacao":true,
                  "destinosPendencias":[
                    {"atividadeId":%d,"destino":{"tipo":"SPRINT","sprintId":%d}},
                    {"atividadeId":%d,"destino":{"tipo":"BACKLOG"}}
                  ]
                }
                """.formatted(atvTransfMesmoPrazo, s3, atvTransfNovoPrazo)).session(login("gestor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.naoConcluidas[?(@.atividadeId == %d)].sprintOrigem.id".formatted(atvTransfMesmoPrazo))
                        .value(hasItem((int) s1)))
                .andExpect(jsonPath("$.naoConcluidas[?(@.atividadeId == %d)].destino.sprint.id".formatted(atvTransfMesmoPrazo))
                        .value(hasItem((int) s3)));

        mvc.perform(get("/api/atividades/{id}/historico", atvTransfMesmoPrazo).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alocacoes", hasSize(3)))
                .andExpect(jsonPath("$.alocacoes[0].origem").value("INICIAL"))
                .andExpect(jsonPath("$.alocacoes[0].desfecho").value("NAO_CONCLUIDA"))
                .andExpect(jsonPath("$.alocacoes[1].origem").value("TRANSFERENCIA"))
                .andExpect(jsonPath("$.alocacoes[1].desfecho").value("NAO_CONCLUIDA"))
                .andExpect(jsonPath("$.alocacoes[2].origem").value("TRANSFERENCIA"))
                .andExpect(jsonPath("$.alocacoes[2].desfecho").value("ALOCADA"));

        Long aloc1 = jdbc.queryForObject(
                "SELECT id FROM atividades_sprints WHERE atividade_id = ? AND sprint_id = ?",
                Long.class, atvTransfMesmoPrazo, s1);
        Long aloc2 = jdbc.queryForObject(
                "SELECT id FROM atividades_sprints WHERE atividade_id = ? AND sprint_id = ?",
                Long.class, atvTransfMesmoPrazo, s2);
        Long origemAloc2 = jdbc.queryForObject(
                "SELECT transferida_da_alocacao_id FROM atividades_sprints WHERE id = ?",
                Long.class, aloc2);
        Long origemAloc3 = jdbc.queryForObject(
                "SELECT transferida_da_alocacao_id FROM atividades_sprints WHERE atividade_id = ? AND sprint_id = ?",
                Long.class, atvTransfMesmoPrazo, s3);
        assertThat(origemAloc2).isEqualTo(aloc1);
        assertThat(origemAloc3).isEqualTo(aloc2);
    }

    @Test
    void encerramentoInvalidoPreservaSprintEAlocacoesIntactas() throws Exception {
        long s1 = criarSprint("Sprint Ativa", "2026-12-01", "2026-12-15");
        long s2 = criarSprint("Sprint Futura", "2026-12-16", "2026-12-30");
        long encerrada = inserirSprintEncerrada("Sprint Antiga",
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 15));
        iniciarSprint(s1);

        long p1 = criarAtividade("Pendência 1", "2026-12-05", chassi, membroChassi);
        long p2 = criarAtividade("Pendência 2", "2026-12-06", freios, membroFreios);
        long conc = criarAtividade("Concluída", "2026-12-07", chassi, membroChassi);

        alocar(s1, p1);
        alocar(s1, p2);
        alocar(s1, conc);
        alterarStatus(conc, "EM_ANDAMENTO");
        alterarStatus(conc, "CONCLUIDA");

        mvc.perform(json(post("/api/sprints/{id}/encerramento", s1), "{\"confirmacao\":false}")
                        .session(login("capitao")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.erros.confirmacao").exists());

        mvc.perform(json(post("/api/sprints/{id}/encerramento", s2), "{\"confirmacao\":true,\"destinosPendencias\":[]}")
                        .session(login("capitao")))
                .andExpect(status().isConflict());

        mvc.perform(json(post("/api/sprints/{id}/encerramento", s1), """
                {
                  "confirmacao":true,
                  "destinosPendencias":[
                    {"atividadeId":%d,"destino":{"tipo":"SPRINT","sprintId":%d},"novoPrazo":"2026-12-25"},
                    {"atividadeId":%d,"destino":{"tipo":"BACKLOG"}}
                  ]
                }
                """.formatted(p1, encerrada, conc)).session(login("capitao")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.pendenciasInvalidas", hasSize(3)));

        assertThat(jdbc.queryForObject("SELECT encerrada_em IS NULL FROM sprints WHERE id = ?", Boolean.class, s1))
                .isTrue();
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM atividades_sprints WHERE sprint_id = ? AND saida_em IS NULL",
                Integer.class, s1)).isEqualTo(3);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM atividades_sprints WHERE sprint_id = ?",
                Integer.class, s2)).isEqualTo(0);
        assertThat(jdbc.queryForObject("SELECT prazo FROM atividades WHERE id = ?", LocalDate.class, p1))
                .isEqualTo(LocalDate.of(2026, 12, 5));
    }

    @Test
    void encerramentoConcorrentePermiteApenasUmFechamento() throws Exception {
        long s1 = criarSprint("Sprint Concorrente", "2026-12-01", "2026-12-15");
        long s2 = criarSprint("Sprint Destino", "2026-12-16", "2026-12-30");
        iniciarSprint(s1);

        long p1 = criarAtividade("Atividade concorrente", "2026-12-08", chassi, membroChassi);
        alocar(s1, p1);

        String body = """
                {
                  "confirmacao":true,
                  "destinosPendencias":[
                    {"atividadeId":%d,"destino":{"tipo":"SPRINT","sprintId":%d}}
                  ]
                }
                """.formatted(p1, s2);

        MockHttpSession sessaoCapitao = login("capitao");
        MockHttpSession sessaoGestor = login("gestor");
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch pronto = new CountDownLatch(2);
        CountDownLatch largada = new CountDownLatch(1);
        List<Integer> statusCodes = Collections.synchronizedList(new ArrayList<>());

        try {
            Future<?> f1 = pool.submit(() -> {
                pronto.countDown();
                largada.await();
                int code = mvc.perform(json(post("/api/sprints/{id}/encerramento", s1), body).session(sessaoCapitao))
                        .andReturn().getResponse().getStatus();
                statusCodes.add(code);
                return null;
            });
            Future<?> f2 = pool.submit(() -> {
                pronto.countDown();
                largada.await();
                int code = mvc.perform(json(post("/api/sprints/{id}/encerramento", s1), body).session(sessaoGestor))
                        .andReturn().getResponse().getStatus();
                statusCodes.add(code);
                return null;
            });

            pronto.await();
            largada.countDown();
            f1.get();
            f2.get();
        } finally {
            pool.shutdownNow();
        }

        assertThat(statusCodes).containsExactlyInAnyOrder(200, 409);
        assertThat(jdbc.queryForObject("SELECT encerrada_em IS NOT NULL FROM sprints WHERE id = ?", Boolean.class, s1))
                .isTrue();
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM atividades_sprints WHERE atividade_id = ? AND sprint_id = ?",
                Integer.class, p1, s2)).isEqualTo(1);
    }

    @Test
    void reaberturaPosEncerramentoPreservaResultadoHistoricoDaSprint() throws Exception {
        long s1 = criarSprint("Sprint Histórica", "2026-12-01", "2026-12-15");
        iniciarSprint(s1);

        long atv = criarAtividade("Validar CAE", "2026-12-10", chassi, membroChassi);
        alocar(s1, atv);
        alterarStatus(atv, "EM_ANDAMENTO");
        alterarStatus(atv, "CONCLUIDA");

        mvc.perform(json(post("/api/sprints/{id}/encerramento", s1), "{\"confirmacao\":true,\"destinosPendencias\":[]}")
                        .session(login("capitao")))
                .andExpect(status().isOk());

        mvc.perform(json(post("/api/atividades/{id}/reabertura", atv),
                        Map.of("motivo", "Ajustar malha após revisão")).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EM_ANDAMENTO"));

        mvc.perform(get("/api/sprints/{id}/resultado", s1).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumo.concluidas").value(1))
                .andExpect(jsonPath("$.concluidas[0].desfecho").value("CONCLUIDA"))
                .andExpect(jsonPath("$.concluidas[0].estadoNoEncerramento").value("CONCLUIDA"))
                .andExpect(jsonPath("$.concluidas[0].estadoAtual").value("EM_ANDAMENTO"))
                .andExpect(jsonPath("$.concluidas[0].reabertaAposEncerramento").value(true));

        mvc.perform(get("/api/sprints/{id}", s1).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.passagens[0].desfecho").value("CONCLUIDA"))
                .andExpect(jsonPath("$.passagens[0].estadoNoEncerramento").value("CONCLUIDA"))
                .andExpect(jsonPath("$.passagens[0].estadoAtual").value("EM_ANDAMENTO"));

        mvc.perform(get("/api/atividades/{id}/historico", atv).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alocacoes[0].desfecho").value("CONCLUIDA"))
                .andExpect(jsonPath("$.alocacoes[0].estadoNoEncerramento").value("CONCLUIDA"))
                .andExpect(jsonPath("$.andamento[0].statusAnterior").value("CONCLUIDA"))
                .andExpect(jsonPath("$.andamento[0].statusNovo").value("EM_ANDAMENTO"));
    }

    @Test
    void permissoesEEscopoEmRetiradaEncerramentoEResultado() throws Exception {
        long s1 = criarSprint("Sprint Escopo", "2026-12-01", "2026-12-15");
        iniciarSprint(s1);

        long atvChassi = criarAtividade("Chassi ativa", "2026-12-05", chassi, membroChassi);
        long atvFreios = criarAtividade("Freios ativa", "2026-12-05", freios, membroFreios);
        long atvInativa = criarAtividade("Motor inativa", "2026-12-05", motorInativo, membroChassi);

        alocar(s1, atvChassi);
        alocar(s1, atvFreios);
        alocar(s1, atvInativa);

        for (String apelido : List.of("liderchassi", "membro-chassi", "orientador")) {
            MockHttpSession sessao = login(apelido);
            mvc.perform(json(post("/api/sprints/{id}/alocacoes/{atv}/retirada", s1, atvChassi), """
                    {"motivo":"Sem permissão","destino":{"tipo":"BACKLOG"}}
                    """).session(sessao))
                    .andExpect(status().isForbidden());
            mvc.perform(json(post("/api/sprints/{id}/encerramento", s1), "{\"confirmacao\":true,\"destinosPendencias\":[]}")
                            .session(sessao))
                    .andExpect(status().isForbidden());
        }

        mvc.perform(json(post("/api/sprints/{id}/alocacoes/{atv}/retirada", s1, atvChassi), """
                {"motivo":"Gestor financeiro autorizado","destino":{"tipo":"BACKLOG"}}
                """).session(login("gestor-fin")))
                .andExpect(status().isOk());

        mvc.perform(json(post("/api/sprints/{id}/encerramento", s1), """
                {
                  "confirmacao":true,
                  "destinosPendencias":[
                    {"atividadeId":%d,"destino":{"tipo":"BACKLOG"}},
                    {"atividadeId":%d,"destino":{"tipo":"BACKLOG"}}
                  ]
                }
                """.formatted(atvFreios, atvInativa)).session(login("gestor-fin")))
                .andExpect(status().isOk());

        mvc.perform(get("/api/sprints/{id}/resultado", s1).session(login("orientador")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumo.totalPassagens").value(2))
                .andExpect(jsonPath("$.resumo.retiradas").value(1))
                .andExpect(jsonPath("$.resumo.naoConcluidas").value(1))
                .andExpect(jsonPath("$.naoConcluidas[*].atividadeId", containsInAnyOrder((int) atvFreios)));

        mvc.perform(get("/api/sprints/{id}/resultado", s1).session(login("membro-freios")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumo.totalPassagens").value(1))
                .andExpect(jsonPath("$.naoConcluidas[*].atividadeId", containsInAnyOrder((int) atvFreios)));

        long sprintVazia = criarSprint("Sprint Sem Passagens", "2026-12-16", "2026-12-30");
        mvc.perform(get("/api/sprints/{id}/resultado", sprintVazia).session(login("orientador")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/sprints/{id}/resultado", sprintVazia).session(login("membro-freios")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/sprints/{id}/resultado", sprintVazia).session(login("capitao")))
                .andExpect(status().isOk());
    }

    @Test
    void transferenciaExigeRequisitosDeAlocacaoMasBacklogAceitaRequisitosAusentes() throws Exception {
        long s1 = criarSprint("Sprint Origem", "2026-12-01", "2026-12-15");
        long s2 = criarSprint("Sprint Destino", "2026-12-16", "2026-12-30");
        iniciarSprint(s1);

        long respTemporario = usuario("membro-temp", Perfil.MEMBRO, chassi);
        long semResp = criarAtividade("Sem responsável após desativação", "2026-12-10", chassi, respTemporario);
        long outraPendente = criarAtividade("Outra pendente válida", "2026-12-10", chassi, membroChassi);
        alocar(s1, semResp);
        alocar(s1, outraPendente);

        mvc.perform(post("/api/usuarios/{id}/desativacao", respTemporario).with(csrf()).session(login("capitao")))
                .andExpect(status().isOk());

        mvc.perform(json(post("/api/sprints/{id}/alocacoes/{atv}/retirada", s1, semResp), """
                {"motivo":"Tentar transferir sem responsável ativo","destino":{"tipo":"SPRINT","sprintId":%d}}
                """.formatted(s2)).session(login("capitao")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.requisitosFaltantes", containsInAnyOrder("RESPONSAVEL_ATIVO")));

        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM atividades_sprints WHERE atividade_id = ? AND sprint_id = ? AND saida_em IS NULL",
                Integer.class, semResp, s1)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM atividades_sprints WHERE sprint_id = ?", Integer.class, s2)).isEqualTo(0);

        mvc.perform(json(post("/api/sprints/{id}/encerramento", s1), """
                {
                  "confirmacao":true,
                  "destinosPendencias":[
                    {"atividadeId":%d,"destino":{"tipo":"SPRINT","sprintId":%d}},
                    {"atividadeId":%d,"destino":{"tipo":"BACKLOG"}}
                  ]
                }
                """.formatted(semResp, s2, outraPendente)).session(login("capitao")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.pendenciasInvalidas[*].atividadeId", containsInAnyOrder((int) semResp)))
                .andExpect(jsonPath("$.pendenciasInvalidas[0].requisitosFaltantes",
                        containsInAnyOrder("RESPONSAVEL_ATIVO")));

        assertThat(jdbc.queryForObject("SELECT encerrada_em IS NULL FROM sprints WHERE id = ?", Boolean.class, s1))
                .isTrue();
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM atividades_sprints WHERE sprint_id = ? AND saida_em IS NULL",
                Integer.class, s1)).isEqualTo(2);

        mvc.perform(json(post("/api/sprints/{id}/encerramento", s1), """
                {
                  "confirmacao":true,
                  "destinosPendencias":[
                    {"atividadeId":%d,"destino":{"tipo":"BACKLOG"}},
                    {"atividadeId":%d,"destino":{"tipo":"BACKLOG"}}
                  ]
                }
                """.formatted(semResp, outraPendente)).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumo.naoConcluidas").value(2));
    }

    @Test
    void historicoEResultadoPreservamAutoresMotivosEDestinosDeCadaMovimento() throws Exception {
        long sA = criarSprint("Sprint A", "2026-12-01", "2026-12-15");
        long sB = criarSprint("Sprint B", "2026-12-16", "2026-12-30");
        iniciarSprint(sA);

        long id = criarAtividade("Suporte de bateria", "2026-12-10", chassi, membroChassi);
        alocar(sA, id);

        mvc.perform(json(post("/api/sprints/{id}/alocacoes/{atv}/retirada", sA, id), """
                {"motivo":"Replanejado pelo capitão","destino":{"tipo":"SPRINT","sprintId":%d}}
                """.formatted(sB)).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alocacaoEncerrada.encerradaPor.id").value((int) capitao))
                .andExpect(jsonPath("$.alocacaoEncerrada.motivo").value("Replanejado pelo capitão"));

        mvc.perform(json(post("/api/sprints/{id}/alocacoes/{atv}/retirada", sB, id), """
                {"motivo":"Aguardando fornecedor","destino":{"tipo":"BACKLOG"}}
                """).session(login("gestor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alocacaoEncerrada.transferidaPor.id").value((int) capitao))
                .andExpect(jsonPath("$.alocacaoEncerrada.motivoEntrada").value("Replanejado pelo capitão"))
                .andExpect(jsonPath("$.alocacaoEncerrada.encerradaPor.id").value((int) gestor))
                .andExpect(jsonPath("$.alocacaoEncerrada.motivo").value("Aguardando fornecedor"));

        mvc.perform(get("/api/atividades/{id}/historico", id).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alocacoes", hasSize(2)))
                .andExpect(jsonPath("$.alocacoes[0].sprint.id").value((int) sA))
                .andExpect(jsonPath("$.alocacoes[0].origem").value("INICIAL"))
                .andExpect(jsonPath("$.alocacoes[0].transferidaPor").value(nullValue()))
                .andExpect(jsonPath("$.alocacoes[0].motivoEntrada").value(nullValue()))
                .andExpect(jsonPath("$.alocacoes[0].encerradaPor.id").value((int) capitao))
                .andExpect(jsonPath("$.alocacoes[0].motivoRetirada").value("Replanejado pelo capitão"))
                .andExpect(jsonPath("$.alocacoes[0].destino.tipo").value("SPRINT"))
                .andExpect(jsonPath("$.alocacoes[0].destino.sprint.id").value((int) sB))
                .andExpect(jsonPath("$.alocacoes[1].sprint.id").value((int) sB))
                .andExpect(jsonPath("$.alocacoes[1].origem").value("TRANSFERENCIA"))
                .andExpect(jsonPath("$.alocacoes[1].transferidaPor.id").value((int) capitao))
                .andExpect(jsonPath("$.alocacoes[1].motivoEntrada").value("Replanejado pelo capitão"))
                .andExpect(jsonPath("$.alocacoes[1].encerradaPor.id").value((int) gestor))
                .andExpect(jsonPath("$.alocacoes[1].motivoRetirada").value("Aguardando fornecedor"))
                .andExpect(jsonPath("$.alocacoes[1].destino.tipo").value("BACKLOG"));

        mvc.perform(get("/api/sprints/{id}/resultado", sA).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.retiradas[0].transferidaPor").value(nullValue()))
                .andExpect(jsonPath("$.retiradas[0].motivoEntrada").value(nullValue()))
                .andExpect(jsonPath("$.retiradas[0].encerradaPor.id").value((int) capitao))
                .andExpect(jsonPath("$.retiradas[0].motivo").value("Replanejado pelo capitão"))
                .andExpect(jsonPath("$.retiradas[0].destino.sprint.id").value((int) sB));

        mvc.perform(get("/api/sprints/{id}/resultado", sB).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.retiradas[0].transferidaPor.id").value((int) capitao))
                .andExpect(jsonPath("$.retiradas[0].motivoEntrada").value("Replanejado pelo capitão"))
                .andExpect(jsonPath("$.retiradas[0].encerradaPor.id").value((int) gestor))
                .andExpect(jsonPath("$.retiradas[0].motivo").value("Aguardando fornecedor"))
                .andExpect(jsonPath("$.retiradas[0].destino.tipo").value("BACKLOG"));
    }

    @Test
    void arquivamentoDeAtividadeAlocadaNaoRegistraDestinoBacklog() throws Exception {
        long sprint = criarSprint("Sprint de teste", "2026-12-01", "2026-12-15");
        long atividade = criarAtividade("Suporte", "2026-12-10", chassi, membroChassi);
        alocar(sprint, atividade);

        mvc.perform(json(post("/api/sprints/{id}/alocacoes/{atv}/retirada", sprint, atividade), """
                {"motivo":"Replanejamento","destino":{"tipo":"BACKLOG"}}
                """).session(login("capitao")))
                .andExpect(status().isOk());
        alocar(sprint, atividade);

        mvc.perform(json(post("/api/atividades/{id}/arquivamento", atividade), """
                {"motivo":"Fora do escopo"}
                """).session(login("capitao")))
                .andExpect(status().isOk());

        mvc.perform(get("/api/atividades/{id}/historico", atividade).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alocacoes[0].destino.tipo").value("BACKLOG"))
                .andExpect(jsonPath("$.alocacoes[1].motivoRetirada").value("Fora do escopo"))
                .andExpect(jsonPath("$.alocacoes[1].destino").value(nullValue()));

        mvc.perform(get("/api/sprints/{id}/resultado", sprint).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.retiradas[0].destino.tipo").value("BACKLOG"))
                .andExpect(jsonPath("$.retiradas[1].motivo").value("Fora do escopo"))
                .andExpect(jsonPath("$.retiradas[1].destino").value(nullValue()));
    }

    @Test
    void encerramentoPreservaEstadoPausadaEEmAndamentoMesmoAposAlteracaoPosterior() throws Exception {
        long s1 = criarSprint("Sprint Estados", "2026-12-01", "2026-12-15");
        long s2 = criarSprint("Sprint Seguinte", "2026-12-16", "2026-12-30");
        iniciarSprint(s1);

        long pausada = criarAtividade("Pendência pausada", "2026-12-10", chassi, membroChassi);
        long emAndamento = criarAtividade("Pendência em andamento", "2026-12-10", chassi, membroChassi);
        alocar(s1, pausada);
        alocar(s1, emAndamento);

        alterarStatus(pausada, "EM_ANDAMENTO");
        alterarStatus(pausada, "PAUSADA");
        alterarStatus(emAndamento, "EM_ANDAMENTO");

        mvc.perform(json(post("/api/sprints/{id}/encerramento", s1), """
                {
                  "confirmacao":true,
                  "destinosPendencias":[
                    {"atividadeId":%d,"destino":{"tipo":"BACKLOG"}},
                    {"atividadeId":%d,"destino":{"tipo":"SPRINT","sprintId":%d}}
                  ]
                }
                """.formatted(pausada, emAndamento, s2)).session(login("capitao")))
                .andExpect(status().isOk());

        alterarStatus(pausada, "EM_ANDAMENTO");
        alterarStatus(pausada, "CONCLUIDA");
        alterarStatus(emAndamento, "CONCLUIDA");

        mvc.perform(get("/api/sprints/{id}/resultado", s1).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.naoConcluidas[?(@.atividadeId == %d)].desfecho".formatted(pausada))
                        .value(hasItem("NAO_CONCLUIDA")))
                .andExpect(jsonPath("$.naoConcluidas[?(@.atividadeId == %d)].estadoNoEncerramento".formatted(pausada))
                        .value(hasItem("PAUSADA")))
                .andExpect(jsonPath("$.naoConcluidas[?(@.atividadeId == %d)].estadoAtual".formatted(pausada))
                        .value(hasItem("CONCLUIDA")))
                .andExpect(jsonPath("$.naoConcluidas[?(@.atividadeId == %d)].estadoNoEncerramento".formatted(emAndamento))
                        .value(hasItem("EM_ANDAMENTO")))
                .andExpect(jsonPath("$.naoConcluidas[?(@.atividadeId == %d)].estadoAtual".formatted(emAndamento))
                        .value(hasItem("CONCLUIDA")));

        mvc.perform(get("/api/sprints/{id}", s1).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.passagens[?(@.atividadeId == %d)].desfecho".formatted(pausada))
                        .value(hasItem("NAO_CONCLUIDA")))
                .andExpect(jsonPath("$.passagens[?(@.atividadeId == %d)].estadoNoEncerramento".formatted(pausada))
                        .value(hasItem("PAUSADA")))
                .andExpect(jsonPath("$.passagens[?(@.atividadeId == %d)].estadoAtual".formatted(pausada))
                        .value(hasItem("CONCLUIDA")));

        mvc.perform(get("/api/atividades/{id}/historico", emAndamento).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alocacoes[0].desfecho").value("NAO_CONCLUIDA"))
                .andExpect(jsonPath("$.alocacoes[0].estadoNoEncerramento").value("EM_ANDAMENTO"))
                .andExpect(jsonPath("$.alocacoes[0].destino.sprint.id").value((int) s2));
    }

    private long criarSprint(String nome, String inicio, String fim) throws Exception {
        String resposta = mvc.perform(json(post("/api/sprints"), """
                {"nome":"%s","inicio":"%s","fim":"%s"}
                """.formatted(nome, inicio, fim)).session(login("capitao")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(resposta, "$.id")).longValue();
    }

    private void iniciarSprint(long sprintId) throws Exception {
        mvc.perform(json(post("/api/sprints/{id}/inicio", sprintId), "{\"confirmacao\":true}")
                        .session(login("capitao")))
                .andExpect(status().isOk());
    }

    private long inserirSprintEncerrada(String nome, LocalDate inicio, LocalDate fim) {
        return jdbc.queryForObject("""
                INSERT INTO sprints (nome, inicio, fim, criada_por_usuario_id, iniciada_em, iniciada_por_usuario_id,
                    encerrada_em, encerrada_por_usuario_id)
                VALUES (?, ?, ?, ?, now() - interval '10 days', ?, now() - interval '1 day', ?)
                RETURNING id""", Long.class, nome, inicio, fim, capitao, capitao, capitao);
    }

    private long criarAtividade(String titulo, String prazo, long subsistemaId, long responsavelId) throws Exception {
        String resposta = mvc.perform(json(post("/api/atividades"), """
                {
                  "titulo":"%s",
                  "estimativaFibonacci":5,
                  "prazo":"%s",
                  "subsistemaIds":[%d],
                  "responsavelIds":[%d]
                }
                """.formatted(titulo, prazo, subsistemaId, responsavelId)).session(login("capitao")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(resposta, "$.id")).longValue();
    }

    private void alocar(long sprintId, long atividadeId) throws Exception {
        mvc.perform(json(post("/api/sprints/{id}/alocacoes", sprintId), "{\"atividadeId\":" + atividadeId + "}")
                        .session(login("capitao")))
                .andExpect(status().isCreated());
    }

    private void alterarStatus(long atividadeId, String status) throws Exception {
        mvc.perform(json(put("/api/atividades/{id}/status", atividadeId), "{\"status\":\"" + status + "\"}")
                        .session(login("capitao")))
                .andExpect(status().isOk());
    }
}
