package com.procobajaerp.backend.governanca.controller;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.procobajaerp.backend.TesteDeIntegracao;
import com.procobajaerp.backend.equipe.domain.Perfil;

class RascunhoGovernancaControllerTest extends TesteDeIntegracao {

    private long capitao;
    private long gestor;

    @BeforeEach
    void cenarioBase() {
        capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        gestor = usuario("gestor", Perfil.GESTOR, null);
        gestorFinanceiro(gestor, capitao);

        long chassi = subsistemaComLider("Chassi", "liderchassi");
        usuario("membro-chassi", Perfil.MEMBRO, chassi);
        usuario("orientador", Perfil.ORIENTADOR, null);
    }

    @Test
    void criaEditaMarcaProntoELimpaProntidaoAoAlterarConteudoComHistoricoESigilo() throws Exception {
        // Perfis sem permissão recebem 403 ao tentar criar Documento.
        for (String ator : new String[] { "liderchassi", "membro-chassi", "orientador" }) {
            mvc.perform(json(post("/api/governanca/documentos"), """
                    {"titulo":"Regra","tipo":"NORMA","conteudo":"Texto"}
                    """).session(login(ator)))
                    .andExpect(status().isForbidden());
        }

        // Gestor cria Documento + v1 em RASCUNHO.
        String docJson = mvc.perform(json(post("/api/governanca/documentos"), """
                {"titulo":"Código de Conduta","tipo":"REGIMENTO",
                 "descricao":"Conduta na oficina e competições","conteudo":"Versão inicial do código."}
                """).session(login("gestor")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.versoes", hasSize(1)))
                .andExpect(jsonPath("$.versoes[0].numeroVersao").value(1))
                .andExpect(jsonPath("$.versoes[0].status").value("RASCUNHO"))
                .andExpect(jsonPath("$.versoes[0].historicoEdicoes", hasSize(1)))
                .andReturn().getResponse().getContentAsString();
        long docId = ((Number) JsonPath.read(docJson, "$.id")).longValue();
        long v1Id = ((Number) JsonPath.read(docJson, "$.versoes[0].id")).longValue();

        // Perfis não administrativos não leem nem alteram o Rascunho ou seu histórico (404 / 403).
        mvc.perform(get("/api/governanca/versoes/{id}", v1Id).session(login("membro-chassi")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/governanca/documentos/{id}", docId).session(login("orientador")))
                .andExpect(status().isNotFound());
        mvc.perform(json(put("/api/governanca/versoes/{id}", v1Id), """
                {"conteudo":"Tentativa","resumoAlteracao":"Invasão"}
                """).session(login("liderchassi")))
                .andExpect(status().isForbidden());

        // Segundo rascunho simultâneo no mesmo Documento retorna 409.
        mvc.perform(post("/api/governanca/documentos/{id}/rascunhos", docId).with(csrf()).session(login("capitao")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("RASCUNHO_JA_EXISTENTE"));

        // Gestor marca v1 como Pronto para publicação.
        mvc.perform(post("/api/governanca/versoes/{id}/pronta", v1Id).with(csrf()).session(login("gestor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.prontaEm").value(notNullValue()))
                .andExpect(jsonPath("$.prontaPor.nome").value("gestor"));

        // Edição alterando o conteúdo limpa automaticamente prontaEm e prontaPor e grava histórico.
        mvc.perform(json(put("/api/governanca/versoes/{id}", v1Id), """
                {"conteudo":"Versão revisada do código de conduta.","resumoAlteracao":"Inclusão de regra de EPI"}
                """).session(login("gestor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.prontaEm").value(nullValue()))
                .andExpect(jsonPath("$.prontaPor").value(nullValue()))
                .andExpect(jsonPath("$.historicoEdicoes", hasSize(2)))
                .andExpect(jsonPath("$.historicoEdicoes[1].resumoAlteracao").value("Inclusão de regra de EPI"));

        // Versão já publicada é imutável (409) e gera novo Rascunho v2 herdando o conteúdo publicado.
        OffsetDateTime agora = OffsetDateTime.now(ZoneOffset.UTC);
        jdbc.update("""
                UPDATE versoes_governanca
                SET status = 'PUBLICADA'::status_versao_governanca,
                    aprovada_por_usuario_id = ?, aprovada_em = ?, publicada_em = ?, vigencia_inicio = ?
                WHERE id = ?""", capitao, agora, agora, agora, v1Id);

        mvc.perform(json(put("/api/governanca/versoes/{id}", v1Id), """
                {"conteudo":"Tentando mudar texto publicado","resumoAlteracao":"Invalido"}
                """).session(login("capitao")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("VERSAO_PUBLICADA_IMUTAVEL"));

        mvc.perform(post("/api/governanca/documentos/{id}/rascunhos", docId).with(csrf()).session(login("capitao")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.numeroVersao").value(2))
                .andExpect(jsonPath("$.status").value("RASCUNHO"))
                .andExpect(jsonPath("$.conteudo").value("Versão revisada do código de conduta."));
    }
}
