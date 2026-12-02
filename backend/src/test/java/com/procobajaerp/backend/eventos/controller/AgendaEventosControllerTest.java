package com.procobajaerp.backend.eventos.controller;

import static org.hamcrest.Matchers.containsInAnyOrder;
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

class AgendaEventosControllerTest extends TesteDeIntegracao {

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private RelogioEventos relogio;

    private long capitao;
    private long gestorFinanceiro;
    private long chassi;
    private long eletronica;
    private long liderChassi;
    private long membroChassi;
    private long orientador;

    @BeforeEach
    void montarCenario() {
        capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        long gestor = usuario("gestor", Perfil.GESTOR, null);
        gestorFinanceiro(gestor, capitao);
        gestorFinanceiro = gestor;
        chassi = subsistemaComLider("Chassi", "liderchassi");
        eletronica = subsistemaComLider("Eletronica", "lidereletronica");
        liderChassi = jdbc.queryForObject("SELECT lider_usuario_id FROM subsistemas WHERE id = ?", Long.class, chassi);
        membroChassi = usuario("membrochassi", Perfil.MEMBRO, chassi);
        orientador = usuario("orientador", Perfil.ORIENTADOR, null);
        relogio.fixar(OffsetDateTime.parse("2026-10-15T12:00:00-03:00"));
    }

    @AfterEach
    void limparRelogio() {
        relogio.restaurar();
    }

    @Test
    void opcoesRefletemCapacidadesDoPerfilESubsistemasAtivos() throws Exception {
        MockHttpSession sessaoCapitao = login("capitao");
        mvc.perform(get("/api/eventos/opcoes").session(sessaoCapitao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.capacidadesModulo.podeCriarQualquerEvento").value(true))
                .andExpect(jsonPath("$.capacidadesModulo.tiposCriaveis", hasSize(3)))
                .andExpect(jsonPath("$.subsistemasAtivos", hasSize(2)));

        MockHttpSession sessaoLider = login("liderchassi");
        mvc.perform(get("/api/eventos/opcoes").session(sessaoLider))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.capacidadesModulo.podeCriarQualquerEvento").value(false))
                .andExpect(jsonPath("$.capacidadesModulo.podeCriarReuniaoProprioSubsistema").value(true))
                .andExpect(jsonPath("$.capacidadesModulo.tiposCriaveis", containsInAnyOrder("REUNIAO")));
    }

    @Test
    void cadastroEAgendaComFiltrosSituacaoTemporalEEscopoPorPerfil() throws Exception {
        MockHttpSession sessaoCapitao = login("capitao");
        MockHttpSession sessaoLider = login("liderchassi");
        MockHttpSession sessaoMembro = login("membrochassi");
        MockHttpSession sessaoOrientador = login("orientador");

        // Líder cria reunião exclusiva do próprio Subsistema (já em andamento às 12:00)
        Map<String, Object> reqReuniaoChassi = payloadEvento(
                "REUNIAO",
                "Alinhamento Chassi",
                "2026-10-15T11:00:00-03:00",
                "2026-10-15T13:00:00-03:00",
                liderChassi,
                Map.of("pauta", "Solda tubular", "semanal", true, "dosGestores", false, "subsistemaIds", List.of(chassi)),
                null);
        String respReuniao = mvc.perform(json(post("/api/eventos").session(sessaoLider), jsonMapper.writeValueAsString(reqReuniaoChassi)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("REUNIAO"))
                .andExpect(jsonPath("$.situacao").value("EM_ANDAMENTO"))
                .andExpect(jsonPath("$.situacaoChamada").value("NAO_INICIADA"))
                .andExpect(jsonPath("$.reuniao.semanal").value(true))
                .andExpect(jsonPath("$.reuniao.subsistemas[0].id").value(chassi))
                .andReturn().getResponse().getContentAsString();
        long reuniaoChassiId = ((Number) JsonPath.read(respReuniao, "$.id")).longValue();

        // Líder não pode criar reunião compartilhada, reunião de gestores ou teste de campo
        Map<String, Object> reqCompartilhada = payloadEvento(
                "REUNIAO",
                "Reunião Geral",
                "2026-10-16T19:00:00-03:00",
                "2026-10-16T20:00:00-03:00",
                null,
                Map.of("pauta", "Integração", "semanal", false, "dosGestores", false, "subsistemaIds", List.of(chassi, eletronica)),
                null);
        mvc.perform(json(post("/api/eventos").session(sessaoLider), jsonMapper.writeValueAsString(reqCompartilhada)))
                .andExpect(status().isForbidden());

        Map<String, Object> reqTeste = payloadEvento(
                "EVENTO",
                "Teste Dinâmico",
                "2026-10-14T08:00:00-03:00",
                "2026-10-14T12:00:00-03:00",
                null,
                null,
                null);
        mvc.perform(json(post("/api/eventos").session(sessaoLider), jsonMapper.writeValueAsString(reqTeste)))
                .andExpect(status().isForbidden());

        // Membro e Orientador não podem criar eventos
        mvc.perform(json(post("/api/eventos").session(sessaoMembro), jsonMapper.writeValueAsString(reqReuniaoChassi)))
                .andExpect(status().isForbidden());
        mvc.perform(json(post("/api/eventos").session(sessaoOrientador), jsonMapper.writeValueAsString(reqTeste)))
                .andExpect(status().isForbidden());

        // Capitão cria Teste de campo passado e Competição futura
        mvc.perform(json(post("/api/eventos").session(sessaoCapitao), jsonMapper.writeValueAsString(reqTeste)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.situacao").value("REALIZADO"));

        Map<String, Object> reqCompeticao = payloadEvento(
                "COMPETICAO",
                "Baja SAE Nacional 2026",
                "2026-11-19T08:00:00-03:00",
                "2026-11-22T18:00:00-03:00",
                gestorFinanceiro,
                null,
                Map.of(
                        "edicao", "2026",
                        "desafioTecnico", "Redução de massa",
                        "modeloVeiculo", "PB-26",
                        "inscricaoInicio", "2026-10-01",
                        "inscricaoFim", "2026-11-05",
                        "observacoes", "Etapa principal"));
        String respComp = mvc.perform(json(post("/api/eventos").session(sessaoCapitao), jsonMapper.writeValueAsString(reqCompeticao)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("COMPETICAO"))
                .andExpect(jsonPath("$.situacao").value("FUTURO"))
                .andExpect(jsonPath("$.competicao.edicao").value("2026"))
                .andExpect(jsonPath("$.competicao.inscricoesAbertas").value(true))
                .andReturn().getResponse().getContentAsString();
        long competicaoId = ((Number) JsonPath.read(respComp, "$.id")).longValue();

        // Agenda completa e filtros
        mvc.perform(get("/api/eventos").session(sessaoMembro))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(3)))
                .andExpect(jsonPath("$.itens[0].nome").value("Teste Dinâmico"))
                .andExpect(jsonPath("$.itens[1].nome").value("Alinhamento Chassi"))
                .andExpect(jsonPath("$.itens[2].nome").value("Baja SAE Nacional 2026"));

        mvc.perform(get("/api/eventos").param("subsistemaId", String.valueOf(chassi)).session(sessaoCapitao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].id").value(reuniaoChassiId));

        mvc.perform(get("/api/eventos")
                        .param("inicio", "2026-10-15")
                        .param("fim", "2026-10-15")
                        .session(sessaoCapitao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].id").value(reuniaoChassiId));

        mvc.perform(get("/api/eventos").param("busca", "nacional").session(sessaoCapitao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].id").value(competicaoId));

        // Orientador vê somente COMPETICAO e recebe 404 para outros tipos
        mvc.perform(get("/api/eventos").session(sessaoOrientador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].id").value(competicaoId));
        mvc.perform(get("/api/eventos/" + reuniaoChassiId).session(sessaoOrientador))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/eventos/" + competicaoId).session(sessaoOrientador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.capacidades.podeEditar").value(false));
    }

    @Test
    void edicaoValidaRegrasETipoImutavelEGestorFinanceiroOperaNormalmente() throws Exception {
        MockHttpSession sessaoGestorFin = login("gestor");
        MockHttpSession sessaoLider = login("liderchassi");

        Map<String, Object> reqReuniao = payloadEvento(
                "REUNIAO",
                "Reunião Semanal Chassi",
                "2026-10-20T19:00:00-03:00",
                "2026-10-20T20:00:00-03:00",
                null,
                Map.of("pauta", "Cronograma", "semanal", true, "dosGestores", false, "subsistemaIds", List.of(chassi)),
                null);
        String criado = mvc.perform(json(post("/api/eventos").session(sessaoGestorFin), jsonMapper.writeValueAsString(reqReuniao)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(criado, "$.id")).longValue();

        // Líder pode editar reunião exclusiva do próprio subsistema
        Map<String, Object> edicaoLider = payloadEvento(
                "REUNIAO",
                "Reunião Semanal Chassi Revisada",
                "2026-10-20T19:30:00-03:00",
                "2026-10-20T21:00:00-03:00",
                membroChassi,
                Map.of("pauta", "Solda e gabarito", "resumo", "A confirmar", "semanal", true, "dosGestores", false, "subsistemaIds", List.of(chassi)),
                null);
        mvc.perform(json(put("/api/eventos/" + id).session(sessaoLider), jsonMapper.writeValueAsString(edicaoLider)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Reunião Semanal Chassi Revisada"))
                .andExpect(jsonPath("$.responsavelPrincipal.id").value(membroChassi));

        // Tentativa de trocar o tipo na edição retorna 422
        Map<String, Object> trocaTipo = payloadEvento(
                "EVENTO",
                "Workshop disfarçado",
                "2026-10-20T19:30:00-03:00",
                "2026-10-20T21:00:00-03:00",
                null,
                null,
                null);
        mvc.perform(json(put("/api/eventos/" + id).session(sessaoGestorFin), jsonMapper.writeValueAsString(trocaTipo)))
                .andExpect(status().isUnprocessableContent());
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
