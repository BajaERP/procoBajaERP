package com.procobajaerp.backend.eventos.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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

class ResponsavelChamadaControllerTest extends TesteDeIntegracao {

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private RelogioEventos relogio;

    private long capitao;
    private long chassi;
    private long eletronica;
    private long liderChassi;
    private long membroChassi;
    private long membroEletronica;
    private long inativo;
    private long orientador;

    @BeforeEach
    void montarCenario() {
        capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        usuario("gestor", Perfil.GESTOR, null);
        chassi = subsistemaComLider("Chassi", "liderchassi");
        eletronica = subsistemaComLider("Eletronica", "lidereletronica");
        liderChassi = jdbc.queryForObject("SELECT lider_usuario_id FROM subsistemas WHERE id = ?", Long.class, chassi);
        membroChassi = usuario("membrochassi", Perfil.MEMBRO, chassi);
        membroEletronica = usuario("membroeletronica", Perfil.MEMBRO, eletronica);
        inativo = usuario("inativo", Perfil.MEMBRO, chassi, false);
        orientador = usuario("orientador", Perfil.ORIENTADOR, null);
        relogio.fixar(OffsetDateTime.parse("2026-10-15T12:00:00-03:00"));
    }

    @AfterEach
    void limparRelogio() {
        relogio.restaurar();
    }

    @Test
    void designaSubstituiERemoveResponsaveisPreservandoLogisticaERefletindoSituacaoDaChamada() throws Exception {
        MockHttpSession sessaoCapitao = login("capitao");
        MockHttpSession sessaoLider = login("liderchassi");
        MockHttpSession sessaoMembro = login("membrochassi");
        MockHttpSession sessaoOrientador = login("orientador");

        // Reunião exclusiva do Chassi
        long reuniaoExclusivaId = criarReuniao("Alinhamento Chassi", false, List.of(chassi), sessaoLider);
        // Reunião compartilhada
        long reuniaoCompartilhadaId = criarReuniao("Integração Geral", false, List.of(chassi, eletronica), sessaoCapitao);
        // Competição
        long competicaoId = criarCompeticao("Baja Nacional", sessaoCapitao);

        // Primeiro definimos explicitamente membroEletronica como responsável APENAS por logística
        String corpoMisto = jsonMapper.writeValueAsString(Map.of(
                "responsaveis", List.of(
                        Map.of("usuarioId", membroEletronica, "registraParticipacao", false, "gerenciaLogistica", true))));
        mvc.perform(json(put("/api/eventos/" + competicaoId + "/responsavel-chamada").session(sessaoCapitao), corpoMisto))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.responsaveis", hasSize(1)))
                .andExpect(jsonPath("$.responsaveis[0].usuario.id").value(membroEletronica))
                .andExpect(jsonPath("$.responsaveis[0].registraParticipacao").value(false))
                .andExpect(jsonPath("$.responsaveis[0].gerenciaLogistica").value(true));

        // Agora atualizamos apenas usuarioIds (responsáveis pela chamada): membroEletronica mantém gerenciaLogistica=true!
        String corpoChamada = jsonMapper.writeValueAsString(Map.of("usuarioIds", List.of(liderChassi, membroChassi)));
        mvc.perform(json(put("/api/eventos/" + competicaoId + "/responsavel-chamada").session(sessaoCapitao), corpoChamada))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.responsaveis", hasSize(3)))
                .andExpect(jsonPath("$.situacaoChamada").value("NAO_INICIADA"));

        // Remover membroChassi mantém liderChassi (chamada) e membroEletronica (logística)
        String corpoReducao = jsonMapper.writeValueAsString(Map.of("usuarioIds", List.of(liderChassi)));
        mvc.perform(json(put("/api/eventos/" + competicaoId + "/responsavel-chamada").session(sessaoCapitao), corpoReducao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.responsaveis", hasSize(2)));

        // Líder designa responsável na própria reunião exclusiva, mas não em compartilhada
        mvc.perform(json(put("/api/eventos/" + reuniaoExclusivaId + "/responsavel-chamada").session(sessaoLider),
                        jsonMapper.writeValueAsString(Map.of("usuarioIds", List.of(membroChassi)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.responsaveis[0].registraParticipacao").value(true));

        mvc.perform(json(put("/api/eventos/" + reuniaoCompartilhadaId + "/responsavel-chamada").session(sessaoLider),
                        jsonMapper.writeValueAsString(Map.of("usuarioIds", List.of(membroChassi)))))
                .andExpect(status().isForbidden());

        // Membro e Orientador não podem designar responsáveis
        mvc.perform(json(put("/api/eventos/" + competicaoId + "/responsavel-chamada").session(sessaoMembro), corpoReducao))
                .andExpect(status().isForbidden());
        mvc.perform(json(put("/api/eventos/" + competicaoId + "/responsavel-chamada").session(sessaoOrientador), corpoReducao))
                .andExpect(status().isForbidden());
        mvc.perform(json(put("/api/eventos/" + reuniaoExclusivaId + "/responsavel-chamada").session(sessaoOrientador), corpoReducao))
                .andExpect(status().isNotFound());

        // Não aceita usuário inativo ou Orientador como responsável (422)
        mvc.perform(json(put("/api/eventos/" + competicaoId + "/responsavel-chamada").session(sessaoCapitao),
                        jsonMapper.writeValueAsString(Map.of("usuarioIds", List.of(inativo)))))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(json(put("/api/eventos/" + competicaoId + "/responsavel-chamada").session(sessaoCapitao),
                        jsonMapper.writeValueAsString(Map.of("usuarioIds", List.of(orientador)))))
                .andExpect(status().isUnprocessableContent());

        // Evolução da situacaoChamada via participacoes_eventos: PENDENTE -> FINALIZADA
        jdbc.update("""
                INSERT INTO participacoes_eventos (evento_id, usuario_id, situacao, registrada_por_usuario_id)
                VALUES (?, ?, 'PRESENTE', ?)""", competicaoId, membroChassi, liderChassi);
        mvc.perform(get("/api/eventos/" + competicaoId).session(sessaoCapitao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacaoChamada").value("PENDENTE"));

        jdbc.update("UPDATE participacoes_eventos SET validado_por_usuario_id = ?, validado_em = now() WHERE evento_id = ?",
                capitao, competicaoId);
        mvc.perform(get("/api/eventos/" + competicaoId).session(sessaoCapitao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacaoChamada").value("FINALIZADA"));

        // Evento cancelado bloqueia alterações (422)
        jdbc.update("UPDATE eventos SET cancelado_em = now(), cancelado_por_usuario_id = ?, motivo_cancelamento = 'Cancelado' WHERE id = ?",
                capitao, reuniaoExclusivaId);
        mvc.perform(json(put("/api/eventos/" + reuniaoExclusivaId + "/responsavel-chamada").session(sessaoCapitao), corpoReducao))
                .andExpect(status().isUnprocessableContent());
    }

    private long criarReuniao(String nome, boolean dosGestores, List<Long> subsistemaIds, MockHttpSession sessao) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("tipo", "REUNIAO");
        body.put("nome", nome);
        body.put("inicioEm", "2026-10-20T19:00:00-03:00");
        body.put("fimEm", "2026-10-20T20:00:00-03:00");
        body.put("reuniao", Map.of(
                "pauta", "Pauta " + nome,
                "semanal", false,
                "dosGestores", dosGestores,
                "subsistemaIds", subsistemaIds));
        String resp = mvc.perform(json(post("/api/eventos").session(sessao), jsonMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(resp, "$.id")).longValue();
    }

    private long criarCompeticao(String nome, MockHttpSession sessao) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("tipo", "COMPETICAO");
        body.put("nome", nome);
        body.put("inicioEm", "2026-11-19T08:00:00-03:00");
        body.put("fimEm", "2026-11-22T18:00:00-03:00");
        body.put("competicao", Map.of(
                "edicao", "2026",
                "inscricaoInicio", "2026-10-01",
                "inscricaoFim", "2026-11-05"));
        String resp = mvc.perform(json(post("/api/eventos").session(sessao), jsonMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(resp, "$.id")).longValue();
    }
}
