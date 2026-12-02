package com.procobajaerp.backend.pessoas.controller;

import java.time.LocalDate;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.procobajaerp.backend.TesteDeIntegracao;
import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.shared.CalendarioConfig;

class OcorrenciaControllerTest extends TesteDeIntegracao {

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
    void liderEncaminhaComSigiloSemConsultaPosteriorECapitaoGestorAnalisamEEncerram() throws Exception {
        // Membro e Orientador não encaminham (403); Líder não encaminha para outro Subsistema (403).
        mvc.perform(json(post("/api/pessoas/ocorrencias"), """
                {"usuarioId":%d,"dataOcorrencia":"%s","descricao":"Tentativa de membro"}
                """.formatted(membroChassi, hoje)).session(login("membro-chassi")))
                .andExpect(status().isForbidden());
        mvc.perform(json(post("/api/pessoas/ocorrencias"), """
                {"usuarioId":%d,"dataOcorrencia":"%s","descricao":"Tentativa de orientador"}
                """.formatted(membroChassi, hoje)).session(login("orientador")))
                .andExpect(status().isForbidden());
        mvc.perform(json(post("/api/pessoas/ocorrencias"), """
                {"usuarioId":%d,"dataOcorrencia":"%s","descricao":"Fora do escopo do Líder"}
                """.formatted(membroEletronica, hoje)).session(login("liderchassi")))
                .andExpect(status().isForbidden());

        // Líder do Chassi encaminha Ocorrência e recebe confirmação resumida SEM o conteúdo confidencial (descricao).
        String respostaEncaminhada = mvc.perform(json(post("/api/pessoas/ocorrencias"), """
                {"usuarioId":%d,"dataOcorrencia":"%s","descricao":"Desrespeitou protocolo de EPI na oficina."}
                """.formatted(membroChassi, hoje)).session(login("liderchassi")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.encaminhada").value(true))
                .andExpect(jsonPath("$.descricao").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        long ocorrenciaId = ((Number) JsonPath.read(respostaEncaminhada, "$.id")).longValue();

        // Negação total de consulta posterior para Líder, Membro e Orientador (inclusive com filtros e acesso direto).
        for (String ator : new String[] { "liderchassi", "membro-chassi", "orientador" }) {
            mvc.perform(get("/api/pessoas/ocorrencias").session(login(ator)))
                    .andExpect(status().isForbidden());
            mvc.perform(get("/api/pessoas/ocorrencias?usuarioId=" + membroChassi).session(login(ator)))
                    .andExpect(status().isForbidden());
            mvc.perform(get("/api/pessoas/ocorrencias/{id}", ocorrenciaId).session(login(ator)))
                    .andExpect(status().isForbidden());
            mvc.perform(json(post("/api/pessoas/ocorrencias/{id}/encerramento", ocorrenciaId), """
                    {"motivo":"Tentativa sem permissão"}
                    """).session(login(ator)))
                    .andExpect(status().isForbidden());
        }

        // Endpoint de Observações também não expõe o ID da Ocorrência (404).
        mvc.perform(get("/api/pessoas/observacoes/{id}", ocorrenciaId).session(login("liderchassi")))
                .andExpect(status().isNotFound());

        // Capitão e Gestor consultam relato confidencial completo e filtram por encerrada.
        mvc.perform(get("/api/pessoas/ocorrencias?encerrada=false&usuarioId=" + membroChassi)
                        .session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].nivelAcesso").value("ADMIN_CONFIDENCIAL"))
                .andExpect(jsonPath("$[0].descricao").value("Desrespeitou protocolo de EPI na oficina."))
                .andExpect(jsonPath("$[0].encerrada").value(false));

        // Gestor encerra análise sem emitir Advertência, exigindo motivo e preservando o relato original.
        mvc.perform(json(post("/api/pessoas/ocorrencias/{id}/encerramento", ocorrenciaId), """
                {"motivo":"Orientação presencial registrada sem necessidade de Advertência."}
                """).session(login("gestor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.encerrada").value(true))
                .andExpect(jsonPath("$.descricao").value("Desrespeitou protocolo de EPI na oficina."))
                .andExpect(jsonPath("$.motivoEncerramento").value("Orientação presencial registrada sem necessidade de Advertência."));

        mvc.perform(get("/api/pessoas/ocorrencias?encerrada=true").session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        // Reencerrar Ocorrência já encerrada retorna 409.
        mvc.perform(json(post("/api/pessoas/ocorrencias/{id}/encerramento", ocorrenciaId), """
                {"motivo":"Repetido"}
                """).session(login("capitao")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("OCORRENCIA_JA_ENCERRADA"));
    }
}
