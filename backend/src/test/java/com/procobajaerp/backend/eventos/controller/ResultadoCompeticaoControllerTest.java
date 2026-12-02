package com.procobajaerp.backend.eventos.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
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

class ResultadoCompeticaoControllerTest extends TesteDeIntegracao {

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private RelogioEventos relogio;

    private long capitao;
    private long chassi;

    @BeforeEach
    void montarCenario() {
        capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        usuario("gestor", Perfil.GESTOR, null);
        chassi = subsistemaComLider("Chassi", "liderchassi");
        usuario("membrochassi", Perfil.MEMBRO, chassi);
        usuario("orientador", Perfil.ORIENTADOR, null);
        relogio.fixar(OffsetDateTime.parse("2026-11-25T10:00:00-03:00"));
    }

    @AfterEach
    void limparRelogio() {
        relogio.restaurar();
    }

    @Test
    void crudOrdenacaoAutorizacaoPorPerfilEValidacoesDeResultados() throws Exception {
        MockHttpSession sessaoCapitao = login("capitao");
        MockHttpSession sessaoGestor = login("gestor");
        MockHttpSession sessaoLider = login("liderchassi");
        MockHttpSession sessaoMembro = login("membrochassi");
        MockHttpSession sessaoOrientador = login("orientador");

        long competicaoId = criarCompeticao("Baja Nacional 2026", sessaoCapitao);
        long eventoComumId = criarEventoComum("Apresentação Interna", sessaoCapitao);

        // Evento não-competição retorna 422
        mvc.perform(get("/api/eventos/" + eventoComumId + "/resultados").session(sessaoCapitao))
                .andExpect(status().isUnprocessableContent());

        // Criar resultados em ordem fora de classificação para verificar ordenação por posicao ASC NULLS LAST, id ASC
        String semPosicaoResp = mvc.perform(json(post("/api/eventos/" + competicaoId + "/resultados").session(sessaoCapitao),
                        jsonMapper.writeValueAsString(payloadResultado("Apresentação de Projeto", null, null, "Destaque técnico"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long idSemPosicao = ((Number) JsonPath.read(semPosicaoResp, "$.id")).longValue();

        mvc.perform(json(post("/api/eventos/" + competicaoId + "/resultados").session(sessaoGestor),
                        jsonMapper.writeValueAsString(payloadResultado("Enduro", 2, new BigDecimal("350.250"), "2o lugar geral"))))
                .andExpect(status().isCreated());

        mvc.perform(json(post("/api/eventos/" + competicaoId + "/resultados").session(sessaoCapitao),
                        jsonMapper.writeValueAsString(payloadResultado("Aceleração", 1, new BigDecimal("75.000"), null))))
                .andExpect(status().isCreated());

        // Leitura liberada para Membro e Orientador ordenada corretamente
        mvc.perform(get("/api/eventos/" + competicaoId + "/resultados").session(sessaoMembro))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].modalidade").value("Aceleração"))
                .andExpect(jsonPath("$[1].modalidade").value("Enduro"))
                .andExpect(jsonPath("$[2].modalidade").value("Apresentação de Projeto"));

        mvc.perform(get("/api/eventos/" + competicaoId + "/resultados").session(sessaoOrientador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));

        // Escrita negada para Líder, Membro e Orientador (403)
        String corpoValido = jsonMapper.writeValueAsString(payloadResultado("Suspension", 3, new BigDecimal("90.000"), null));
        mvc.perform(json(post("/api/eventos/" + competicaoId + "/resultados").session(sessaoLider), corpoValido))
                .andExpect(status().isForbidden());
        mvc.perform(json(post("/api/eventos/" + competicaoId + "/resultados").session(sessaoMembro), corpoValido))
                .andExpect(status().isForbidden());
        mvc.perform(json(post("/api/eventos/" + competicaoId + "/resultados").session(sessaoOrientador), corpoValido))
                .andExpect(status().isForbidden());

        // Edição e remoção pelo Capitão
        mvc.perform(json(put("/api/eventos/" + competicaoId + "/resultados/" + idSemPosicao).session(sessaoCapitao),
                        jsonMapper.writeValueAsString(payloadResultado("Apresentação de Projeto", 5, new BigDecimal("110.500"), "Finalista"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.posicao").value(5));

        mvc.perform(json(delete("/api/eventos/" + competicaoId + "/resultados/" + idSemPosicao).session(sessaoCapitao), ""))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/eventos/" + competicaoId + "/resultados").session(sessaoCapitao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        // Validações (422): nenhum dado informado, posicao < 1, pontuacao < 0
        mvc.perform(json(post("/api/eventos/" + competicaoId + "/resultados").session(sessaoCapitao),
                        jsonMapper.writeValueAsString(payloadResultado("Tração", null, null, "   "))))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(json(post("/api/eventos/" + competicaoId + "/resultados").session(sessaoCapitao),
                        jsonMapper.writeValueAsString(payloadResultado("Tração", 0, null, null))))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(json(post("/api/eventos/" + competicaoId + "/resultados").session(sessaoCapitao),
                        jsonMapper.writeValueAsString(payloadResultado("Tração", null, new BigDecimal("-1.0"), null))))
                .andExpect(status().isUnprocessableContent());

        // Competição cancelada bloqueia escrita (422) mas preserva leitura
        jdbc.update("UPDATE eventos SET cancelado_em = now(), cancelado_por_usuario_id = ?, motivo_cancelamento = 'Cancelada' WHERE id = ?",
                capitao, competicaoId);
        mvc.perform(json(post("/api/eventos/" + competicaoId + "/resultados").session(sessaoCapitao), corpoValido))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(get("/api/eventos/" + competicaoId + "/resultados").session(sessaoOrientador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    private static Map<String, Object> payloadResultado(
            String modalidade,
            Integer posicao,
            BigDecimal pontuacao,
            String descricao) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("modalidade", modalidade);
        body.put("posicao", posicao);
        body.put("pontuacao", pontuacao);
        body.put("descricao", descricao);
        return body;
    }

    private long criarCompeticao(String nome, MockHttpSession sessao) throws Exception {
        Map<String, Object> body = Map.of(
                "tipo", "COMPETICAO",
                "nome", nome,
                "inicioEm", "2026-11-19T08:00:00-03:00",
                "fimEm", "2026-11-22T18:00:00-03:00",
                "competicao", Map.of("edicao", "2026"));
        String resp = mvc.perform(json(post("/api/eventos").session(sessao), jsonMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(resp, "$.id")).longValue();
    }

    private long criarEventoComum(String nome, MockHttpSession sessao) throws Exception {
        Map<String, Object> body = Map.of(
                "tipo", "EVENTO",
                "nome", nome,
                "inicioEm", "2026-10-23T09:00:00-03:00",
                "fimEm", "2026-10-23T12:00:00-03:00");
        String resp = mvc.perform(json(post("/api/eventos").session(sessao), jsonMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(resp, "$.id")).longValue();
    }
}
