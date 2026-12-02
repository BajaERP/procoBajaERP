package com.procobajaerp.backend.pessoas.controller;

import java.time.LocalDate;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.procobajaerp.backend.TesteDeIntegracao;
import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.shared.CalendarioConfig;

class AdvertenciaControllerTest extends TesteDeIntegracao {

    private long membroChassi;
    private long membroEletronica;
    private LocalDate hoje;

    @BeforeEach
    void cenarioBase() {
        long capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        long gestor = usuario("gestor", Perfil.GESTOR, null);
        gestorFinanceiro(gestor, capitao);

        long chassi = subsistemaComLider("Chassi", "liderchassi");
        long eletronica = subsistemaComLider("Eletrônica", "lidereletronica");
        membroChassi = usuario("membro-chassi", Perfil.MEMBRO, chassi);
        membroEletronica = usuario("membro-eletronica", Perfil.MEMBRO, eletronica);
        usuario("orientador", Perfil.ORIENTADOR, null);

        hoje = LocalDate.now(CalendarioConfig.FUSO_DA_EQUIPE);
    }

    @Test
    void emiteComunicaProtegeNotasInternasRegistraCienciaERevogaPreservandoTextoOriginal() throws Exception {
        // Orientador bloqueado (403); Líder não emite Advertência (403).
        mvc.perform(get("/api/pessoas/advertencias").session(login("orientador")))
                .andExpect(status().isForbidden());
        mvc.perform(json(post("/api/pessoas/advertencias"), """
                {"usuarioId":%d,"dataOcorrencia":"%s","motivoFormal":"Atraso","notasInternas":"Segredo"}
                """.formatted(membroChassi, hoje)).session(login("liderchassi")))
                .andExpect(status().isForbidden());

        // Encaminha Ocorrência prévia para vincular à Advertência.
        String ocChassi = mvc.perform(json(post("/api/pessoas/ocorrencias"), """
                {"usuarioId":%d,"dataOcorrencia":"%s","descricao":"Descumprimento reiterado de prazo."}
                """.formatted(membroChassi, hoje)).session(login("liderchassi")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long ocChassiId = ((Number) JsonPath.read(ocChassi, "$.id")).longValue();

        String ocEletr = mvc.perform(json(post("/api/pessoas/ocorrencias"), """
                {"usuarioId":%d,"dataOcorrencia":"%s","descricao":"Outro caso"}
                """.formatted(membroEletronica, hoje)).session(login("lidereletronica")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long ocEletrId = ((Number) JsonPath.read(ocEletr, "$.id")).longValue();

        // Vínculo com Ocorrência de outro integrante falha semanticamente (422).
        mvc.perform(json(post("/api/pessoas/advertencias"), """
                {"usuarioId":%d,"dataOcorrencia":"%s","motivoFormal":"Prazo","ocorrenciaOrigemId":%d}
                """.formatted(membroChassi, hoje, ocEletrId)).session(login("capitao")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("OCORRENCIA_OUTRO_INTEGRANTE"));

        // Emite sem comunicar ainda (RASCUNHO_EMITIDA).
        String emitidaJson = mvc.perform(json(post("/api/pessoas/advertencias"), """
                {"usuarioId":%d,"dataOcorrencia":"%s",
                 "motivoFormal":"Descumprimento reiterado de prazo operacional",
                 "notasInternas":"Relato confidencial do Líder após duas conversas.",
                 "ocorrenciaOrigemId":%d}
                """.formatted(membroChassi, hoje, ocChassiId)).session(login("capitao")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.situacao").value("RASCUNHO_EMITIDA"))
                .andExpect(jsonPath("$.ocorrenciaOrigemId").value(ocChassiId))
                .andExpect(jsonPath("$.notasInternas").value("Relato confidencial do Líder após duas conversas."))
                .andReturn().getResponse().getContentAsString();
        long advId = ((Number) JsonPath.read(emitidaJson, "$.id")).longValue();

        // Antes da comunicação: invisível ao destinatário e revogação falha (409).
        mvc.perform(get("/api/pessoas/advertencias").session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", empty()));
        mvc.perform(get("/api/pessoas/advertencias/{id}", advId).session(login("membro-chassi")))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/pessoas/advertencias/{id}/ciencia", advId).with(csrf()).session(login("membro-chassi")))
                .andExpect(status().isNotFound());
        mvc.perform(json(post("/api/pessoas/advertencias/{id}/revogacao", advId), """
                {"motivo":"Ainda não foi comunicada"}
                """).session(login("gestor")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("ADVERTENCIA_NAO_COMUNICADA"));

        // Comunica formalmente com textoFormal.
        mvc.perform(json(post("/api/pessoas/advertencias/{id}/comunicacao", advId), """
                {"textoFormal":"Fica registrada Advertência formal referente à ausência não justificada nas entregas."}
                """).session(login("gestor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("COMUNICADA"))
                .andExpect(jsonPath("$.comunicadoEm").value(notNullValue()));

        // Destinatário lê APENAS conteúdo formal, sem ocorrenciaOrigemId nem notasInternas.
        mvc.perform(get("/api/pessoas/advertencias/{id}", advId).session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.textoFormal")
                        .value("Fica registrada Advertência formal referente à ausência não justificada nas entregas."))
                .andExpect(jsonPath("$.ocorrenciaOrigemId").value(nullValue()))
                .andExpect(jsonPath("$.notasInternas").value(nullValue()));

        // Líder e outro Membro não enxergam Advertência do colega.
        mvc.perform(get("/api/pessoas/advertencias/{id}", advId).session(login("liderchassi")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/pessoas/advertencias?usuarioId=" + membroChassi).session(login("membro-eletronica")))
                .andExpect(status().isForbidden());

        // Somente destinatário confirma ciência (Capitão -> 403); destinatário -> CIENTE; duplicidade -> 409.
        mvc.perform(post("/api/pessoas/advertencias/{id}/ciencia", advId).with(csrf()).session(login("capitao")))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/pessoas/advertencias/{id}/ciencia", advId).with(csrf()).session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("CIENTE"))
                .andExpect(jsonPath("$.cienciaEm").value(notNullValue()))
                .andExpect(jsonPath("$.ocorrenciaOrigemId").value(nullValue()))
                .andExpect(jsonPath("$.notasInternas").value(nullValue()));

        mvc.perform(post("/api/pessoas/advertencias/{id}/ciencia", advId).with(csrf()).session(login("membro-chassi")))
                .andExpect(status().isConflict());

        // Revoga mantendo textoFormal imutável (trigger trg_advertencia_comunicada_imutavel intacto).
        mvc.perform(json(post("/api/pessoas/advertencias/{id}/revogacao", advId), """
                {"motivo":"Reenquadramento após apresentação de justificativa documental."}
                """).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("REVOGADA"))
                .andExpect(jsonPath("$.motivoRevogacao")
                        .value("Reenquadramento após apresentação de justificativa documental."))
                .andExpect(jsonPath("$.textoFormal")
                        .value("Fica registrada Advertência formal referente à ausência não justificada nas entregas."));

        // Destinatário continua consultando como REVOGADA, sem notas internas; Capitão pode emitir nova Advertência.
        mvc.perform(get("/api/pessoas/advertencias/{id}", advId).session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("REVOGADA"))
                .andExpect(jsonPath("$.notasInternas").value(nullValue()));

        mvc.perform(json(post("/api/pessoas/advertencias"), """
                {"usuarioId":%d,"dataOcorrencia":"%s","motivoFormal":"Nova advertência com texto corrigido"}
                """.formatted(membroChassi, hoje)).session(login("gestor")))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/pessoas/advertencias?usuarioId=" + membroChassi).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }
}
