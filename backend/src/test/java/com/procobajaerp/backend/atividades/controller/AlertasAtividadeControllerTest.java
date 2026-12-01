package com.procobajaerp.backend.atividades.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.procobajaerp.backend.RelogioDeTeste;
import com.procobajaerp.backend.TesteDeIntegracao;
import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.shared.CalendarioConfig;

/**
 * Alertas e indicações calculados na leitura (#157), com relógio fixo para testar as fronteiras de data no fuso
 * de Brasília. 03:00 UTC é a meia-noite em {@code America/Sao_Paulo}.
 */
class AlertasAtividadeControllerTest extends TesteDeIntegracao {

    @TestConfiguration
    static class RelogioFixo {
        @Bean
        @Primary
        RelogioDeTeste relogioDeTeste() {
            return new RelogioDeTeste(Instant.parse("2026-11-01T15:00:00Z"), CalendarioConfig.FUSO_DA_EQUIPE);
        }
    }

    @Autowired
    private RelogioDeTeste relogio;

    private long capitao;
    private long chassi;
    private long eletronica;
    private long membroChassi;
    private long membroEletronica;

    @BeforeEach
    void cenarioBase() {
        relogio.ajustar("2026-11-01T15:00:00Z");
        capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        chassi = subsistemaComLider("Chassi", "liderchassi");
        eletronica = subsistemaComLider("Eletrônica", "lidereletronica");
        membroChassi = usuario("membro-chassi", Perfil.MEMBRO, chassi);
        membroEletronica = usuario("membro-eletronica", Perfil.MEMBRO, eletronica);
        usuario("orientador", Perfil.ORIENTADOR, null);
    }

    @Test
    void poucoProgressoESegundaMetadeComecamNaMeiaNoiteDoDiaOito() throws Exception {
        long sprint = inserirSprintEmAndamento("Sprint 1", LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 15));
        long naoIniciada = criarAtividade("Não iniciada", chassi, null, List.of(membroChassi));
        long emAndamento = criarAtividade("Em andamento", chassi, null, List.of(membroChassi));
        long pausada = criarAtividade("Pausada", chassi, null, List.of(membroChassi));
        alocar(naoIniciada, sprint);
        alocar(emAndamento, sprint);
        alocar(pausada, sprint);
        alterarStatus(emAndamento, "EM_ANDAMENTO");
        alterarStatus(pausada, "EM_ANDAMENTO");
        alterarStatus(pausada, "PAUSADA");

        relogio.ajustar("2026-11-08T02:59:59Z"); // 07/11, 23:59:59 em Brasília
        detalhe(naoIniciada).andExpect(jsonPath("$.alertas.poucoProgresso").value(false));
        detalheSprint(sprint)
                .andExpect(jsonPath("$.alertas.dataInicioAlertaPoucoProgresso").value("2026-11-08"))
                .andExpect(jsonPath("$.alertas.segundaMetadeAtingida").value(false));

        relogio.ajustar("2026-11-08T03:00:00Z"); // 08/11, 00:00 em Brasília
        detalhe(naoIniciada).andExpect(jsonPath("$.alertas.poucoProgresso").value(true));
        detalhe(emAndamento).andExpect(jsonPath("$.alertas.poucoProgresso").value(false));
        detalhe(pausada).andExpect(jsonPath("$.alertas.poucoProgresso").value(true));
        detalheSprint(sprint)
                .andExpect(jsonPath("$.alertas.segundaMetadeAtingida").value(true))
                .andExpect(jsonPath("$.alertas.dataFinalAtingida").value(false));
        listar("capitao", "POUCO_PROGRESSO")
                .andExpect(jsonPath("$[*].id").value(containsInAnyOrder((int) naoIniciada, (int) pausada)));

        relogio.ajustar("2026-11-15T03:00:00Z"); // 15/11, último dia da Sprint
        detalheSprint(sprint).andExpect(jsonPath("$.alertas.dataFinalAtingida").value(true));
        // O sinal da Sprint não encerra nada sozinho.
        assertThat(jdbc.queryForObject("SELECT encerrada_em IS NULL FROM sprints WHERE id = ?", Boolean.class, sprint))
                .isTrue();
    }

    @Test
    void atividadeSoFicaAtrasadaNoDiaSeguinteAoPrazoEEnquantoEstiverEmAndamento() throws Exception {
        long atividade = criarAtividade("Usinar cubo", chassi, "2026-11-10", List.of(membroChassi));
        long naoIniciada = criarAtividade("Comprar parafusos", chassi, "2026-11-10", List.of(membroChassi));
        alterarStatus(atividade, "EM_ANDAMENTO");

        relogio.ajustar("2026-11-11T02:59:59Z"); // ainda 10/11 em Brasília
        detalhe(atividade).andExpect(jsonPath("$.alertas.atrasada").value(false));

        relogio.ajustar("2026-11-11T03:00:00Z"); // 11/11 em Brasília
        detalhe(atividade).andExpect(jsonPath("$.alertas.atrasada").value(true));
        detalhe(naoIniciada).andExpect(jsonPath("$.alertas.atrasada").value(false));
        listar("capitao", "ATRASADA").andExpect(jsonPath("$[*].id").value(contains((int) atividade)));

        alterarStatus(atividade, "PAUSADA");
        detalhe(atividade).andExpect(jsonPath("$.alertas.atrasada").value(false));
    }

    @Test
    void atividadeArquivadaNaoAlerta() throws Exception {
        long atividade = criarAtividade("Desenho antigo", chassi, "2026-11-10", List.of(membroChassi));
        alterarStatus(atividade, "EM_ANDAMENTO");
        relogio.ajustar("2026-11-20T15:00:00Z");
        detalhe(atividade).andExpect(jsonPath("$.alertas.atrasada").value(true));

        mvc.perform(json(post("/api/atividades/{id}/arquivamento", atividade), Map.of("motivo", "Substituída"))
                        .session(login("capitao")))
                .andExpect(status().isOk());

        detalhe(atividade).andExpect(jsonPath("$.alertas.atrasada").value(false));
    }

    @Test
    void transferidaAcompanhaAAtividadeNaNovaSprint() throws Exception {
        long anterior = inserirSprintEncerrada("Sprint 1", LocalDate.of(2026, 10, 15), LocalDate.of(2026, 10, 31));
        long atual = inserirSprintEmAndamento("Sprint 2", LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 15));
        long transferida = criarAtividade("Montar suspensão", chassi, null, List.of(membroChassi));
        long normal = criarAtividade("Pintar quadro", chassi, null, List.of(membroChassi));
        long passagemAnterior = inserirPassagemEncerrada(transferida, anterior, "NAO_CONCLUIDA");
        transferir(transferida, atual, passagemAnterior);
        alocar(normal, atual);

        detalhe(transferida)
                .andExpect(jsonPath("$.alertas.transferida").value(true))
                .andExpect(jsonPath("$.quantidadeTransferencias").value(1))
                .andExpect(jsonPath("$.alocacaoAtual").value(notNullValue()));
        detalhe(normal).andExpect(jsonPath("$.alertas.transferida").value(false));
        listar("capitao", "TRANSFERIDA").andExpect(jsonPath("$[*].id").value(contains((int) transferida)));
    }

    @Test
    void perderOUltimoResponsavelAtivoSinalizaSemRemoverAAlocacao() throws Exception {
        long sprint = inserirSprintEmAndamento("Sprint 1", LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 15));
        long alocada = criarAtividade("Calibrar freio", chassi, null, List.of(membroChassi));
        long noBacklog = criarAtividade("Ideia solta", chassi, null, List.of());
        alocar(alocada, sprint);
        detalhe(alocada).andExpect(jsonPath("$.alertas.semResponsavelAtivo").value(false));

        jdbc.update("UPDATE usuarios SET ativo = false WHERE id = ?", membroChassi);

        detalhe(alocada)
                .andExpect(jsonPath("$.alertas.semResponsavelAtivo").value(true))
                .andExpect(jsonPath("$.alocacaoAtual").value(notNullValue()));
        // Sem Alocação aberta, não há o que sinalizar.
        detalhe(noBacklog).andExpect(jsonPath("$.alertas.semResponsavelAtivo").value(false));
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM atividades_sprints WHERE atividade_id = ? AND saida_em IS NULL", Long.class,
                alocada)).isEqualTo(1L);
        listar("capitao", "SEM_RESPONSAVEL_ATIVO").andExpect(jsonPath("$[*].id").value(contains((int) alocada)));
    }

    @Test
    void filtroDeAlertaRespeitaOEscopoDeLeituraDoPerfil() throws Exception {
        long doChassi = criarAtividade("Atrasada do Chassi", chassi, "2026-11-05", List.of(membroChassi));
        long daEletronica = criarAtividade("Atrasada da Eletrônica", eletronica, "2026-11-05", List.of());
        alterarStatus(doChassi, "EM_ANDAMENTO");
        alterarStatus(daEletronica, "EM_ANDAMENTO");
        relogio.ajustar("2026-11-20T15:00:00Z");

        listar("membro-eletronica", "ATRASADA").andExpect(jsonPath("$[*].id").value(contains((int) daEletronica)));
        listar("orientador", "ATRASADA")
                .andExpect(jsonPath("$[*].id").value(containsInAnyOrder((int) doChassi, (int) daEletronica)));
        listar("membro-eletronica", "TRANSFERIDA").andExpect(jsonPath("$").value(empty()));
        mvc.perform(get("/api/atividades/{id}", doChassi).session(login("membro-eletronica")))
                .andExpect(status().isNotFound());
    }

    @Test
    void alertasEEscopoComTransferenciaEncerramentoEDesativacaoReaisPelaApi() throws Exception {
        String s1Json = mvc.perform(json(post("/api/sprints"), """
                {"nome":"Sprint 1 Real","inicio":"2026-11-01","fim":"2026-11-15"}
                """).session(login("capitao")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long s1 = ((Number) JsonPath.read(s1Json, "$.id")).longValue();
        String s2Json = mvc.perform(json(post("/api/sprints"), """
                {"nome":"Sprint 2 Real","inicio":"2026-11-16","fim":"2026-11-30"}
                """).session(login("capitao")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long s2 = ((Number) JsonPath.read(s2Json, "$.id")).longValue();

        mvc.perform(json(post("/api/sprints/{id}/inicio", s1), "{\"confirmacao\":true}")
                        .session(login("capitao")))
                .andExpect(status().isOk());

        long doChassi = ((Number) JsonPath.read(mvc.perform(json(post("/api/atividades"), """
                {"titulo":"Balança chassi","estimativaFibonacci":5,"prazo":"2026-11-10","subsistemaIds":[%d],"responsavelIds":[%d]}
                """.formatted(chassi, membroChassi)).session(login("capitao")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id")).longValue();
        long daEletronica = ((Number) JsonPath.read(mvc.perform(json(post("/api/atividades"), """
                {"titulo":"Chicote painel","estimativaFibonacci":3,"prazo":"2026-11-12","subsistemaIds":[%d],"responsavelIds":[%d]}
                """.formatted(eletronica, membroEletronica)).session(login("capitao")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id")).longValue();

        mvc.perform(json(post("/api/sprints/{id}/alocacoes", s1), "{\"atividadeId\":" + doChassi + "}")
                        .session(login("capitao"))).andExpect(status().isCreated());
        mvc.perform(json(post("/api/sprints/{id}/alocacoes", s1), "{\"atividadeId\":" + daEletronica + "}")
                        .session(login("capitao"))).andExpect(status().isCreated());

        // Transferência via retirada antecipada + transferência via encerramento pela API real.
        mvc.perform(json(post("/api/sprints/{id}/alocacoes/{atv}/retirada", s1, doChassi), """
                {"motivo":"Reorganizar carga","destino":{"tipo":"SPRINT","sprintId":%d}}
                """.formatted(s2)).session(login("capitao")))
                .andExpect(status().isOk());
        mvc.perform(json(post("/api/sprints/{id}/encerramento", s1), """
                {"confirmacao":true,"destinosPendencias":[{"atividadeId":%d,"destino":{"tipo":"SPRINT","sprintId":%d}}]}
                """.formatted(daEletronica, s2)).session(login("capitao")))
                .andExpect(status().isOk());

        detalhe(doChassi).andExpect(jsonPath("$.alertas.transferida").value(true));
        detalhe(daEletronica).andExpect(jsonPath("$.alertas.transferida").value(true));
        listar("capitao", "TRANSFERIDA")
                .andExpect(jsonPath("$[*].id").value(containsInAnyOrder((int) doChassi, (int) daEletronica)));

        // Desativação do último Responsável preserva alocação aberta em s2 e sinaliza reatribuição.
        mvc.perform(post("/api/usuarios/{id}/desativacao", membroChassi).with(csrf()).session(login("capitao")))
                .andExpect(status().isOk());

        detalhe(doChassi)
                .andExpect(jsonPath("$.alertas.transferida").value(true))
                .andExpect(jsonPath("$.alertas.semResponsavelAtivo").value(true))
                .andExpect(jsonPath("$.alocacaoAtual.sprint.id").value((int) s2));

        mvc.perform(get("/api/atividades/quadro").param("sprintId", String.valueOf(s2)).session(login("membro-eletronica")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumo.total").value(1))
                .andExpect(jsonPath("$.colunas.naoIniciada[*].id").value(contains((int) daEletronica)))
                .andExpect(jsonPath("$.colunas.naoIniciada[0].alertas.transferida").value(true));

        mvc.perform(get("/api/atividades/quadro").param("sprintId", String.valueOf(s2)).session(login("orientador")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumo.total").value(2))
                .andExpect(jsonPath("$.resumo.transferidas").value(2))
                .andExpect(jsonPath("$.resumo.semResponsavelAtivo").value(1));

        mvc.perform(get("/api/sprints/{id}/resultado", s2).session(login("membro-eletronica")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumo.totalPassagens").value(1))
                .andExpect(jsonPath("$.emAberto[*].atividadeId").value(contains((int) daEletronica)));

        mvc.perform(get("/api/atividades/{id}", doChassi).session(login("membro-eletronica")))
                .andExpect(status().isNotFound());
    }

    private ResultActions detalhe(long atividade) throws Exception {
        return mvc.perform(get("/api/atividades/{id}", atividade).session(login("capitao")))
                .andExpect(status().isOk());
    }

    private ResultActions detalheSprint(long sprint) throws Exception {
        return mvc.perform(get("/api/sprints/{id}", sprint).session(login("capitao")))
                .andExpect(status().isOk());
    }

    private ResultActions listar(String apelido, String alerta) throws Exception {
        return mvc.perform(get("/api/atividades").param("alerta", alerta).session(login(apelido)))
                .andExpect(status().isOk());
    }

    private void alterarStatus(long atividade, String novo) throws Exception {
        mvc.perform(json(put("/api/atividades/{id}/status", atividade), "{\"status\":\"%s\"}".formatted(novo))
                        .session(login("capitao")))
                .andExpect(status().isOk());
    }

    private long criarAtividade(String titulo, long subsistema, String prazo, List<Long> responsaveis)
            throws Exception {
        String campoPrazo = prazo == null ? "" : ",\"prazo\":\"%s\"".formatted(prazo);
        String resposta = mvc.perform(json(post("/api/atividades"), """
                {"titulo":"%s","subsistemaIds":[%d],"responsavelIds":%s%s}
                """.formatted(titulo, subsistema, responsaveis, campoPrazo)).session(login("capitao")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(resposta, "$.id")).longValue();
    }

    private long inserirSprintEmAndamento(String nome, LocalDate inicio, LocalDate fim) {
        return jdbc.queryForObject("""
                INSERT INTO sprints (nome, inicio, fim, criada_por_usuario_id, iniciada_em, iniciada_por_usuario_id)
                VALUES (?, ?, ?, ?, now(), ?)
                RETURNING id""", Long.class, nome, inicio, fim, capitao, capitao);
    }

    private long inserirSprintEncerrada(String nome, LocalDate inicio, LocalDate fim) {
        return jdbc.queryForObject("""
                INSERT INTO sprints (nome, inicio, fim, criada_por_usuario_id, iniciada_em, iniciada_por_usuario_id,
                    encerrada_em, encerrada_por_usuario_id)
                VALUES (?, ?, ?, ?, now() - interval '10 days', ?, now() - interval '1 day', ?)
                RETURNING id""", Long.class, nome, inicio, fim, capitao, capitao, capitao);
    }

    private void alocar(long atividade, long sprint) {
        jdbc.update("""
                INSERT INTO atividades_sprints (atividade_id, sprint_id, origem)
                VALUES (?, ?, 'INICIAL'::tipo_entrada_sprint)""", atividade, sprint);
    }

    private long inserirPassagemEncerrada(long atividade, long sprint, String estadoNoEncerramento) {
        return jdbc.queryForObject("""
                INSERT INTO atividades_sprints (atividade_id, sprint_id, origem, entrada_em, saida_em,
                    estado_no_encerramento, encerrada_por_usuario_id)
                VALUES (?, ?, 'INICIAL'::tipo_entrada_sprint, now() - interval '10 days', now() - interval '1 day',
                    ?::estado_atividade, ?)
                RETURNING id""", Long.class, atividade, sprint, estadoNoEncerramento, capitao);
    }

    private void transferir(long atividade, long sprint, long daAlocacao) {
        jdbc.update("""
                INSERT INTO atividades_sprints (atividade_id, sprint_id, origem, transferida_da_alocacao_id,
                    transferida_por_usuario_id, motivo_transferencia)
                VALUES (?, ?, 'TRANSFERENCIA'::tipo_entrada_sprint, ?, ?, 'Não terminou na Sprint 1')""",
                atividade, sprint, daAlocacao, capitao);
    }
}
