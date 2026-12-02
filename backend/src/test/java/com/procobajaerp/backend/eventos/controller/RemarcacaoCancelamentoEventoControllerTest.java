package com.procobajaerp.backend.eventos.controller;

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

class RemarcacaoCancelamentoEventoControllerTest extends TesteDeIntegracao {

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private RelogioEventos relogio;

    private long capitao;
    private long chassi;
    private long eletronica;
    private long liderChassi;
    private long membroChassi;

    @BeforeEach
    void montarCenario() {
        capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        usuario("gestor", Perfil.GESTOR, null);
        chassi = subsistemaComLider("Chassi", "liderchassi");
        eletronica = subsistemaComLider("Eletronica", "lidereletronica");
        liderChassi = jdbc.queryForObject("SELECT lider_usuario_id FROM subsistemas WHERE id = ?", Long.class, chassi);
        membroChassi = usuario("membrochassi", Perfil.MEMBRO, chassi);
        usuario("orientador", Perfil.ORIENTADOR, null);
        relogio.fixar(OffsetDateTime.parse("2026-10-15T12:00:00-03:00"));
    }

    @AfterEach
    void limparRelogio() {
        relogio.restaurar();
    }

    @Test
    void remarcacaoAntesEDepoisDaChamadaFinalEValidacoes() throws Exception {
        MockHttpSession sessaoCapitao = login("capitao");
        MockHttpSession sessaoLider = login("liderchassi");
        MockHttpSession sessaoOrientador = login("orientador");

        long reuniaoId = criarReuniao("Reunião Chassi", false, List.of(chassi), sessaoLider);
        long competicaoId = criarCompeticao("Baja Sul", sessaoCapitao);

        // Antes da chamada final: motivo opcional aceito
        Map<String, Object> remarcarSemMotivo = new LinkedHashMap<>();
        remarcarSemMotivo.put("inicioEm", "2026-10-21T19:00:00-03:00");
        remarcarSemMotivo.put("fimEm", "2026-10-21T20:30:00-03:00");
        mvc.perform(json(post("/api/eventos/" + reuniaoId + "/remarcacao").session(sessaoLider),
                        jsonMapper.writeValueAsString(remarcarSemMotivo)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inicioEm").value("2026-10-21T22:00:00Z"));

        // Mesmo horário rejeitado (422)
        mvc.perform(json(post("/api/eventos/" + reuniaoId + "/remarcacao").session(sessaoLider),
                        jsonMapper.writeValueAsString(remarcarSemMotivo)))
                .andExpect(status().isUnprocessableContent());

        // Período invertido rejeitado (422)
        mvc.perform(json(post("/api/eventos/" + reuniaoId + "/remarcacao").session(sessaoLider),
                        jsonMapper.writeValueAsString(Map.of(
                                "inicioEm", "2026-10-22T20:00:00-03:00",
                                "fimEm", "2026-10-22T19:00:00-03:00"))))
                .andExpect(status().isUnprocessableContent());

        // Marca chamada final em participacoes_eventos
        jdbc.update("""
                INSERT INTO participacoes_eventos (evento_id, usuario_id, situacao, registrada_por_usuario_id, validado_por_usuario_id, validado_em)
                VALUES (?, ?, 'PRESENTE', ?, ?, now())""", reuniaoId, membroChassi, liderChassi, capitao);

        // Após chamada final: exige motivo obrigatório (422 sem motivo, 200 com motivo)
        Map<String, Object> remarcarPosChamadaSemMotivo = Map.of(
                "inicioEm", "2026-10-22T19:00:00-03:00",
                "fimEm", "2026-10-22T20:00:00-03:00");
        mvc.perform(json(post("/api/eventos/" + reuniaoId + "/remarcacao").session(sessaoLider),
                        jsonMapper.writeValueAsString(remarcarPosChamadaSemMotivo)))
                .andExpect(status().isUnprocessableContent());

        Map<String, Object> remarcarPosChamadaComMotivo = Map.of(
                "inicioEm", "2026-10-22T19:00:00-03:00",
                "fimEm", "2026-10-22T20:00:00-03:00",
                "motivo", "Laboratório fechado por manutenção.");
        mvc.perform(json(post("/api/eventos/" + reuniaoId + "/remarcacao").session(sessaoLider),
                        jsonMapper.writeValueAsString(remarcarPosChamadaComMotivo)))
                .andExpect(status().isOk());

        // Histórico em ordem decrescente
        mvc.perform(get("/api/eventos/" + reuniaoId + "/remarcacoes").session(sessaoLider))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].motivo").value("Laboratório fechado por manutenção."));

        // Orientador não enxerga remarcações de reunião (404), mas enxerga competição (200)
        mvc.perform(get("/api/eventos/" + reuniaoId + "/remarcacoes").session(sessaoOrientador))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/eventos/" + competicaoId + "/remarcacoes").session(sessaoOrientador))
                .andExpect(status().isOk());
    }

    @Test
    void cancelamentoRespeitaEscopoDoLiderEPreservaHistoricoBloqueandoMutacoes() throws Exception {
        MockHttpSession sessaoCapitao = login("capitao");
        MockHttpSession sessaoGestor = login("gestor");
        MockHttpSession sessaoLider = login("liderchassi");

        long reuniaoExclusivaId = criarReuniao("Chassi Técnica", false, List.of(chassi), sessaoLider);
        long reuniaoCompartilhadaId = criarReuniao("Integração Chassi+Eletronica", false, List.of(chassi, eletronica), sessaoCapitao);
        long reuniaoGestoresId = criarReuniao("Diretoria", true, List.of(), sessaoGestor);
        long eventoComumId = criarEventoSimples("Teste de Pista", sessaoCapitao);

        // Líder NÃO pode cancelar reunião compartilhada, de gestores ou evento comum (403)
        String motivo = jsonMapper.writeValueAsString(Map.of("motivo", "Conflito de horário"));
        mvc.perform(json(post("/api/eventos/" + reuniaoCompartilhadaId + "/cancelamento").session(sessaoLider), motivo))
                .andExpect(status().isForbidden());
        mvc.perform(json(post("/api/eventos/" + reuniaoGestoresId + "/cancelamento").session(sessaoLider), motivo))
                .andExpect(status().isForbidden());
        mvc.perform(json(post("/api/eventos/" + eventoComumId + "/cancelamento").session(sessaoLider), motivo))
                .andExpect(status().isForbidden());

        // Remarca antes de cancelar para comprovar preservação do histórico
        mvc.perform(json(post("/api/eventos/" + reuniaoExclusivaId + "/remarcacao").session(sessaoLider),
                        jsonMapper.writeValueAsString(Map.of(
                                "inicioEm", "2026-10-25T19:00:00-03:00",
                                "fimEm", "2026-10-25T20:00:00-03:00",
                                "motivo", "Ajuste prévio"))))
                .andExpect(status().isOk());

        // Líder cancela sua reunião exclusiva
        mvc.perform(json(post("/api/eventos/" + reuniaoExclusivaId + "/cancelamento").session(sessaoLider),
                        jsonMapper.writeValueAsString(Map.of("motivo", "Chuva forte no campus"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("CANCELADO"))
                .andExpect(jsonPath("$.cancelamento.motivo").value("Chuva forte no campus"))
                .andExpect(jsonPath("$.capacidades.podeCancelar").value(false))
                .andExpect(jsonPath("$.capacidades.podeRemarcar").value(false));

        // Oculto na agenda padrão, presente com incluirCancelados=true, e histórico preservado
        mvc.perform(get("/api/eventos").session(sessaoLider))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(3)));
        mvc.perform(get("/api/eventos").param("incluirCancelados", "true").session(sessaoLider))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(4)));
        mvc.perform(get("/api/eventos/" + reuniaoExclusivaId + "/remarcacoes").session(sessaoLider))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        // Cancelar novamente ou remarcar evento cancelado retorna 422
        mvc.perform(json(post("/api/eventos/" + reuniaoExclusivaId + "/cancelamento").session(sessaoCapitao), motivo))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(json(post("/api/eventos/" + reuniaoExclusivaId + "/remarcacao").session(sessaoCapitao),
                        jsonMapper.writeValueAsString(Map.of("inicioEm", "2026-10-28T19:00:00-03:00"))))
                .andExpect(status().isUnprocessableContent());
    }

    private long criarReuniao(String nome, boolean dosGestores, List<Long> subsistemaIds, MockHttpSession sessao) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("tipo", "REUNIAO");
        body.put("nome", nome);
        body.put("inicioEm", "2026-10-20T19:00:00-03:00");
        body.put("fimEm", "2026-10-20T20:00:00-03:00");
        body.put("reuniao", Map.of(
                "pauta", "Pauta",
                "semanal", false,
                "dosGestores", dosGestores,
                "subsistemaIds", subsistemaIds));
        String resp = mvc.perform(json(post("/api/eventos").session(sessao), jsonMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(resp, "$.id")).longValue();
    }

    private long criarEventoSimples(String nome, MockHttpSession sessao) throws Exception {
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
}
