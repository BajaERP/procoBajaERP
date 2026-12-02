package com.procobajaerp.backend.governanca.controller;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.procobajaerp.backend.TesteDeIntegracao;
import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.governanca.service.RelogioGovernanca;

class PublicacaoGovernancaControllerTest extends TesteDeIntegracao {

    @Autowired
    private RelogioGovernanca relogio;

    private OffsetDateTime t0;

    @BeforeEach
    void cenarioBase() {
        t0 = OffsetDateTime.of(2026, 12, 10, 12, 0, 0, 0, ZoneOffset.UTC);
        relogio.fixar(t0);

        long capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        long gestor = usuario("gestor", Perfil.GESTOR, null);
        gestorFinanceiro(gestor, capitao);

        long chassi = subsistemaComLider("Chassi", "liderchassi");
        usuario("membro-chassi", Perfil.MEMBRO, chassi);
        usuario("orientador", Perfil.ORIENTADOR, null);
        usuario("inativo", Perfil.MEMBRO, chassi, false);
    }

    @AfterEach
    void limparRelogio() {
        relogio.restaurar();
    }

    @Test
    void publicaComProntidaoControleDeRevisaoVigenciaFuturaEAtribuicaoInicialAosAtivos() throws Exception {
        // 1) Gestor cria Documento -> v1 RASCUNHO sem marcação pronta.
        String docGestorJson = mvc.perform(json(post("/api/governanca/documentos"), """
                {"titulo":"Norma de Soldagem","tipo":"NORMA","conteudo":"Texto v1"}
                """).session(login("gestor")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long docGestorId = ((Number) JsonPath.read(docGestorJson, "$.id")).longValue();
        long v1GestorId = ((Number) JsonPath.read(docGestorJson, "$.versoes[0].id")).longValue();
        String hashAntigo = JsonPath.read(docGestorJson, "$.versoes[0].revisaoHash");

        // Gestor não publica (403); Capitão não publica rascunho de Gestor sem "Pronto" (409).
        mvc.perform(post("/api/governanca/versoes/{id}/publicacao", v1GestorId).with(csrf()).session(login("gestor")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/governanca/versoes/{id}/publicacao", v1GestorId).with(csrf()).session(login("capitao")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("RASCUNHO_NAO_PRONTO"));

        // Gestor edita e marca pronta -> revisão mudou, logo revisaoEsperada antiga falha com 409 RASCUNHO_DESATUALIZADO!
        mvc.perform(json(put("/api/governanca/versoes/{id}", v1GestorId), """
                {"conteudo":"Texto v1 revisado pelo gestor","resumoAlteracao":"Ajuste fino"}
                """).session(login("gestor")))
                .andExpect(status().isOk());

        String prontaJson = mvc.perform(post("/api/governanca/versoes/{id}/pronta", v1GestorId).with(csrf())
                        .session(login("gestor")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String hashAtual = JsonPath.read(prontaJson, "$.revisaoHash");

        mvc.perform(json(post("/api/governanca/versoes/{id}/publicacao", v1GestorId), """
                {"revisaoEsperada":"%s"}
                """.formatted(hashAntigo)).session(login("capitao")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("RASCUNHO_DESATUALIZADO"));

        // Capitão publica v1 com vigência imediata usando hashAtual -> atribui 5 ativos (inclusive Capitão), exclui inativo!
        mvc.perform(json(post("/api/governanca/versoes/{id}/publicacao", v1GestorId), """
                {"revisaoEsperada":"%s"}
                """.formatted(hashAtual)).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacaoVigencia").value("VIGENTE"))
                .andExpect(jsonPath("$.publicadaEm").value(notNullValue()));

        Integer atribuidos = jdbc.queryForObject(
                "SELECT count(*) FROM aceites_governanca WHERE versao_governanca_id = ?", Integer.class, v1GestorId);
        org.junit.jupiter.api.Assertions.assertEquals(5, atribuidos);

        // 2) Rascunho preparado apenas pelo Capitão pode ser publicado diretamente sem marcação pronta, com vigência futura!
        relogio.fixar(t0.plusHours(1));
        String v2Json = mvc.perform(json(post("/api/governanca/documentos/{id}/rascunhos", docGestorId), """
                {"conteudo":"Norma de Soldagem v2 futura","resumoAlteracao":"Atualização anual"}
                """).session(login("capitao")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long v2Id = ((Number) JsonPath.read(v2Json, "$.id")).longValue();

        OffsetDateTime vigenciaFutura = t0.plusDays(5);
        mvc.perform(json(post("/api/governanca/versoes/{id}/publicacao", v2Id), """
                {"vigenciaInicio":"%s"}
                """.formatted(vigenciaFutura)).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacaoVigencia").value("FUTURA"));

        // Antes de vigenciaFutura: Membro já lê v2 futura publicada, mas v1 continua VIGENTE!
        mvc.perform(get("/api/governanca/versoes/{id}", v2Id).session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacaoVigencia").value("FUTURA"));
        mvc.perform(get("/api/governanca/documentos/{id}/vigente", docGestorId).session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numeroVersao").value(1));

        // Apenas uma Versão futura por Documento: v3 futura falha com 409 VERSAO_FUTURA_JA_EXISTENTE.
        String v3Json = mvc.perform(json(post("/api/governanca/documentos/{id}/rascunhos", docGestorId), """
                {"conteudo":"Tentativa v3 futura"}
                """).session(login("capitao")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long v3Id = ((Number) JsonPath.read(v3Json, "$.id")).longValue();

        mvc.perform(json(post("/api/governanca/versoes/{id}/publicacao", v3Id), """
                {"vigenciaInicio":"%s"}
                """.formatted(t0.plusDays(10))).session(login("capitao")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("VERSAO_FUTURA_JA_EXISTENTE"));

        // Quando o relógio alcança vigenciaFutura, v2 torna-se VIGENTE e v1 torna-se ENCERRADA automaticamente!
        relogio.fixar(vigenciaFutura);
        mvc.perform(get("/api/governanca/documentos/{id}/vigente", docGestorId).session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numeroVersao").value(2))
                .andExpect(jsonPath("$.situacaoVigencia").value("VIGENTE"));
        mvc.perform(get("/api/governanca/versoes/{id}", v1GestorId).session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacaoVigencia").value("ENCERRADA"));
    }
}
