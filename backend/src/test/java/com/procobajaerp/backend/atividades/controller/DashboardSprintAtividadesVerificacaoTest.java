package com.procobajaerp.backend.atividades.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import org.springframework.mock.web.MockHttpSession;

import com.jayway.jsonpath.JsonPath;
import com.procobajaerp.backend.RelogioDeTeste;
import com.procobajaerp.backend.TesteDeIntegracao;
import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.shared.CalendarioConfig;

/**
 * Verificação da entrega do cartão de Sprint e Atividades para o Dashboard ({@code #175}).
 */
class DashboardSprintAtividadesVerificacaoTest extends TesteDeIntegracao {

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
    private long motorInativo;
    private long membroChassi;

    @BeforeEach
    void montarCenario() {
        relogio.ajustar("2026-11-01T15:00:00Z");
        capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        usuario("gestor", Perfil.GESTOR, null);
        chassi = subsistemaComLider("Chassi", "liderchassi");
        long eletronica = subsistemaComLider("Eletronica", "lidereletronica");
        motorInativo = subsistema("Motor Inativo");
        membroChassi = usuario("membrochassi", Perfil.MEMBRO, chassi);
        usuario("membromotor", Perfil.MEMBRO, motorInativo);
        usuario("orientador", Perfil.ORIENTADOR, null);
        usuario("membroeletronica", Perfil.MEMBRO, eletronica);
    }

    @Test
    void semSprintEmAndamentoComHistoricoDeEncerradaERecortePorPerfil() throws Exception {
        MockHttpSession sessaoCapitao = login("capitao");
        MockHttpSession sessaoOrientador = login("orientador");
        MockHttpSession sessaoMembro = login("membrochassi");

        long sprintEncerrada = inserirSprintEncerrada("Sprint Outubro", LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 15));
        long ativAtiva = criarAtividade("Suporte Pedal", chassi, "2026-10-12", List.of(membroChassi));
        long ativInativa = criarAtividade("Banco de Dados Inativo", motorInativo, "2026-10-12", List.of(capitao));
        inserirPassagemEncerrada(ativAtiva, sprintEncerrada, "CONCLUIDA");
        inserirPassagemEncerrada(ativInativa, sprintEncerrada, "NAO_CONCLUIDA");

        // Sem Sprint em andamento -> sprint null, resumo zero e sprint encerrada selecionável
        mvc.perform(get("/api/atividades/quadro").session(sessaoCapitao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprint").value(nullValue()))
                .andExpect(jsonPath("$.resumo.total").value(0))
                .andExpect(jsonPath("$.sprintsSelecionaveis", hasSize(1)));

        // Selecionando a Sprint encerrada: Orientador vê apenas a atividade do subsistema ativo e recebe 404 na inativa
        mvc.perform(get("/api/atividades/quadro").param("sprintId", String.valueOf(sprintEncerrada)).session(sessaoOrientador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumo.total").value(1));
        mvc.perform(get("/api/sprints/" + sprintEncerrada + "/resultado").session(sessaoOrientador))
                .andExpect(status().isOk());
        mvc.perform(get("/api/atividades/" + ativInativa).session(sessaoOrientador))
                .andExpect(status().isNotFound());

        // Membro não vê atividade exclusiva de outro subsistema sem vínculo
        mvc.perform(get("/api/atividades/" + ativInativa).session(sessaoMembro))
                .andExpect(status().isNotFound());
    }

    @Test
    void sprintAtualLimitesTemporaisIndicacoesOficiaisECapacidades() throws Exception {
        MockHttpSession sessaoCapitao = login("capitao");
        MockHttpSession sessaoMembro = login("membrochassi");
        MockHttpSession sessaoOrientador = login("orientador");

        long sprintAtual = inserirSprintEmAndamento("Sprint Novembro", LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 15));
        long atrasada = criarAtividade("Soldar Chassi", chassi, "2026-11-05", List.of(membroChassi));
        long poucoProgresso = criarAtividade("Usinar Mangote", chassi, "2026-11-14", List.of(membroChassi));
        alocar(atrasada, sprintAtual);
        alocar(poucoProgresso, sprintAtual);

        // Inicia "Soldar Chassi" para habilitar sinal oficial de atraso no dia seguinte ao prazo
        mvc.perform(json(put("/api/atividades/" + atrasada + "/status"), "{\"status\":\"EM_ANDAMENTO\"}")
                        .session(sessaoMembro))
                .andExpect(status().isOk());

        // Antes da segunda metade (07/11) e ainda não vencida -> sem alertas
        relogio.ajustar("2026-11-06T02:59:59Z"); // 05/11 23:59:59 BRT
        mvc.perform(get("/api/atividades/quadro").param("apenasMinhas", "true").session(sessaoMembro))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumo.atrasadas").value(0))
                .andExpect(jsonPath("$.resumo.poucoProgresso").value(0));

        // Em 08/11 00:00 BRT -> atrasada=1 e poucoProgresso=1; Membro possui capacidade de agir, Orientador não
        relogio.ajustar("2026-11-08T03:00:00Z");
        mvc.perform(get("/api/atividades/quadro").param("apenasMinhas", "true").session(sessaoMembro))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumo.atrasadas").value(1))
                .andExpect(jsonPath("$.resumo.poucoProgresso").value(1))
                .andExpect(jsonPath("$.colunas.emAndamento[0].alertas.atrasada").value(true))
                .andExpect(jsonPath("$.colunas.emAndamento[0].capacidades.podeAlterarAndamento").value(true))
                .andExpect(jsonPath("$.colunas.naoIniciada[0].alertas.poucoProgresso").value(true));

        mvc.perform(get("/api/atividades").param("alerta", "ATRASADA").session(sessaoOrientador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].capacidades.podeAlterarAndamento").value(false))
                .andExpect(jsonPath("$[0].capacidades.podeEditarPlanejamento").value(false));

        mvc.perform(get("/api/atividades/quadro").session(sessaoCapitao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprint.id").value(sprintAtual))
                .andExpect(jsonPath("$.resumo.total").value(2));
    }

    private long criarAtividade(String titulo, long subsistema, String prazo, List<Long> responsaveis) throws Exception {
        String corpo = jsonMapperWrite(Map.of(
                "titulo", titulo,
                "subsistemaIds", List.of(subsistema),
                "responsavelIds", responsaveis,
                "prazo", prazo));
        String resp = mvc.perform(json(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/atividades"), corpo)
                        .session(login("capitao")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(resp, "$.id")).longValue();
    }

    private String jsonMapperWrite(Map<String, Object> body) {
        return """
                {"titulo":"%s","subsistemaIds":%s,"responsavelIds":%s,"prazo":"%s"}
                """.formatted(body.get("titulo"), body.get("subsistemaIds"), body.get("responsavelIds"), body.get("prazo"));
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

    private void inserirPassagemEncerrada(long atividade, long sprint, String estadoNoEncerramento) {
        jdbc.update("""
                INSERT INTO atividades_sprints (atividade_id, sprint_id, origem, entrada_em, saida_em,
                    estado_no_encerramento, encerrada_por_usuario_id)
                VALUES (?, ?, 'INICIAL'::tipo_entrada_sprint, now() - interval '10 days', now() - interval '1 day',
                    ?::estado_atividade, ?)""", atividade, sprint, estadoNoEncerramento, capitao);
    }
}
