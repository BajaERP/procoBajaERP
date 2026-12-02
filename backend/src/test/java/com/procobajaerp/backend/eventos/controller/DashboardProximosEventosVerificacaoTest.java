package com.procobajaerp.backend.eventos.controller;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;

import com.jayway.jsonpath.JsonPath;
import com.procobajaerp.backend.TesteDeIntegracao;
import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.eventos.service.RelogioEventos;

import tools.jackson.databind.json.JsonMapper;

/**
 * Verificação de contrato do cartão de Próximos Eventos do Dashboard (#135): janela padrão de 30 dias via
 * {@code apenasProximos=true}, ordenação cronológica crescente, exclusão de eventos encerrados/cancelados e campo
 * {@code referenciaAbertura}.
 */
class DashboardProximosEventosVerificacaoTest extends TesteDeIntegracao {

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private RelogioEventos relogio;

    private long chassi;
    private long liderChassi;

    @BeforeEach
    void prepararCenario() {
        usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        chassi = subsistemaComLider("Chassi", "liderchassi");
        liderChassi = jdbc.queryForObject("SELECT lider_usuario_id FROM subsistemas WHERE id = ?", Long.class, chassi);
        usuario("membrochassi", Perfil.MEMBRO, chassi);
        usuario("orientador", Perfil.ORIENTADOR, null);
        relogio.fixar(OffsetDateTime.parse("2026-10-15T12:00:00-03:00"));
    }

    @AfterEach
    void limparRelogio() {
        relogio.restaurar();
    }

    @Test
    void apenasProximosAplicaJanela30DiasExcluiCanceladosERealizadosEExpõeReferenciaAbertura() throws Exception {
        MockHttpSession sessaoCapitao = login("capitao");
        MockHttpSession sessaoMembro = login("membrochassi");
        MockHttpSession sessaoOrientador = login("orientador");

        // Estado vazio inicial na janela de próximos eventos.
        mvc.perform(get("/api/eventos?apenasProximos=true").session(sessaoMembro))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", empty()));

        // 1) Já realizado no mesmo dia (08:00-10:00 < 12:00) -> excluído.
        mvc.perform(json(post("/api/eventos").session(sessaoCapitao), jsonMapper.writeValueAsString(payloadEvento(
                "EVENTO", "Treino Manhã Encerrado", "2026-10-15T08:00:00-03:00", "2026-10-15T10:00:00-03:00", null, null, null))))
                .andExpect(status().isCreated());

        // 2) Em andamento agora (11:00-13:00 contém 12:00) -> incluído (#1 na ordem).
        String respAndamento = mvc.perform(json(post("/api/eventos").session(sessaoCapitao), jsonMapper.writeValueAsString(payloadEvento(
                "REUNIAO", "Daily Chassi", "2026-10-15T11:00:00-03:00", "2026-10-15T13:00:00-03:00",
                liderChassi, Map.of("pauta", "Montagem", "semanal", true, "dosGestores", false, "subsistemaIds", List.of(chassi)), null))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long idAndamento = ((Number) JsonPath.read(respAndamento, "$.id")).longValue();

        // 3) Futuro dentro da janela exata no dia +30 (2026-11-14) -> incluído (#2 na ordem).
        String respDia30 = mvc.perform(json(post("/api/eventos").session(sessaoCapitao), jsonMapper.writeValueAsString(payloadEvento(
                "COMPETICAO", "Baja Regional", "2026-11-14T08:00:00-03:00", "2026-11-15T18:00:00-03:00",
                null, null, Map.of("edicao", "2026", "etapa", "Sul")))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long idDia30 = ((Number) JsonPath.read(respDia30, "$.id")).longValue();

        // 4) Futuro além de 30 dias (+31 dias: 2026-11-15) -> excluído por padrão, incluído com fim explícito.
        String respDia31 = mvc.perform(json(post("/api/eventos").session(sessaoCapitao), jsonMapper.writeValueAsString(payloadEvento(
                "EVENTO", "Workshop Futuro Distante", "2026-11-15T14:00:00-03:00", "2026-11-15T17:00:00-03:00", null, null, null))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long idDia31 = ((Number) JsonPath.read(respDia31, "$.id")).longValue();

        // 5) Futuro próximo depois cancelado -> sempre excluído em apenasProximos=true, mesmo com incluirCancelados=true.
        String respCancelado = mvc.perform(json(post("/api/eventos").session(sessaoCapitao), jsonMapper.writeValueAsString(payloadEvento(
                "EVENTO", "Visita Técnica Cancelada", "2026-10-20T09:00:00-03:00", "2026-10-20T12:00:00-03:00", null, null, null))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long idCancelado = ((Number) JsonPath.read(respCancelado, "$.id")).longValue();
        mvc.perform(json(post("/api/eventos/" + idCancelado + "/cancelamento").session(sessaoCapitao), """
                {"motivo":"Sem transporte disponível"}
                """))
                .andExpect(status().isOk());

        // Consulta padrão do cartão (apenasProximos=true, inclusive ignorando incluirCancelados=true).
        mvc.perform(get("/api/eventos?apenasProximos=true&incluirCancelados=true").session(sessaoMembro))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(2)))
                .andExpect(jsonPath("$.itens[*].nome", contains("Daily Chassi", "Baja Regional")))
                .andExpect(jsonPath("$.itens[0].situacao").value("EM_ANDAMENTO"))
                .andExpect(jsonPath("$.itens[0].referenciaAbertura").value("/eventos/" + idAndamento))
                .andExpect(jsonPath("$.itens[1].situacao").value("FUTURO"))
                .andExpect(jsonPath("$.itens[1].referenciaAbertura").value("/eventos/" + idDia30));

        // Orientador vê apenas competições na janela de próximos eventos (PoliticaEventos).
        mvc.perform(get("/api/eventos?apenasProximos=true").session(sessaoOrientador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].nome").value("Baja Regional"))
                .andExpect(jsonPath("$.itens[0].referenciaAbertura").value("/eventos/" + idDia30));

        // Sobrescrita explícita de inicio/fim amplia a janela mantendo exclusão de realizados e cancelados.
        mvc.perform(get("/api/eventos?apenasProximos=true&inicio=2026-10-15&fim=2026-11-30").session(sessaoMembro))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(3)))
                .andExpect(jsonPath("$.itens[*].id", contains((int) idAndamento, (int) idDia30, (int) idDia31)));
    }

    private static Map<String, Object> payloadEvento(
            String tipo,
            String nome,
            String inicioEm,
            String fimEm,
            Long responsavelPrincipalUsuarioId,
            Map<String, Object> reuniao,
            Map<String, Object> competicao) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("tipo", tipo);
        body.put("nome", nome);
        body.put("descricao", "Descrição de " + nome);
        body.put("inicioEm", inicioEm);
        body.put("fimEm", fimEm);
        body.put("localNome", "Oficina Baja");
        body.put("cidade", "Cornélio Procópio");
        body.put("uf", "pr");
        body.put("responsavelPrincipalUsuarioId", responsavelPrincipalUsuarioId);
        body.put("reuniao", reuniao);
        body.put("competicao", competicao);
        return body;
    }
}
