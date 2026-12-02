package com.procobajaerp.backend.pessoas.controller;

import java.time.LocalDate;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.procobajaerp.backend.TesteDeIntegracao;
import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.shared.CalendarioConfig;

class ObservacaoControllerTest extends TesteDeIntegracao {

    private long chassi;
    private long eletronica;
    private long liderChassi;
    private long membroChassi;
    private long colegaChassi;
    private long membroEletronica;
    private LocalDate hoje;

    @BeforeEach
    void cenarioBase() {
        long capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        long gestor = usuario("gestor", Perfil.GESTOR, null);
        gestorFinanceiro(gestor, capitao);

        chassi = subsistema("Chassi");
        liderChassi = usuario("liderchassi", Perfil.LIDER, chassi);
        jdbc.update("UPDATE subsistemas SET lider_usuario_id = ?, ativo = true WHERE id = ?", liderChassi, chassi);

        eletronica = subsistemaComLider("Eletrônica", "lidereletronica");
        membroChassi = usuario("membro-chassi", Perfil.MEMBRO, chassi);
        colegaChassi = usuario("colega-chassi", Perfil.MEMBRO, chassi);
        membroEletronica = usuario("membro-eletronica", Perfil.MEMBRO, eletronica);
        usuario("orientador", Perfil.ORIENTADOR, null);

        hoje = LocalDate.now(CalendarioConfig.FUSO_DA_EQUIPE);
    }

    @Test
    void publicaConsultaECorrigeObservacoesRespeitandoEscopoEPerdaDeAcessoAoSubsistema() throws Exception {
        // Orientador e Membro não publicam (403); Orientador não consulta (403).
        mvc.perform(get("/api/pessoas/observacoes").session(login("orientador")))
                .andExpect(status().isForbidden());
        mvc.perform(json(post("/api/pessoas/observacoes"), """
                {"usuarioId":%d,"dataOcorrencia":"%s","descricao":"Sem permissão"}
                """.formatted(membroChassi, hoje)).session(login("membro-chassi")))
                .andExpect(status().isForbidden());

        // Líder do Chassi não pode publicar para integrante da Eletrônica (403).
        mvc.perform(json(post("/api/pessoas/observacoes"), """
                {"usuarioId":%d,"dataOcorrencia":"%s","descricao":"Fora do escopo"}
                """.formatted(membroEletronica, hoje)).session(login("liderchassi")))
                .andExpect(status().isForbidden());

        // Líder do Chassi publica Observação cotidiana para membroChassi (201).
        String criadaJson = mvc.perform(json(post("/api/pessoas/observacoes"), """
                {"usuarioId":%d,"dataOcorrencia":"%s","descricao":"Organizou bancada e conferiu torque dos prisioneiros."}
                """.formatted(membroChassi, hoje)).session(login("liderchassi")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nivelAcesso").value("COTIDIANA"))
                .andExpect(jsonPath("$.subsistemaReferencia.nome").value("Chassi"))
                .andReturn().getResponse().getContentAsString();
        long obsId = ((Number) JsonPath.read(criadaJson, "$.id")).longValue();

        // Visibilidade: integrante citado, Líder do Chassi, Capitão e Gestor leem; colega, outro Líder e Eletrônica -> 404/oculto.
        mvc.perform(get("/api/pessoas/observacoes/{id}", obsId).session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.descricao").value("Organizou bancada e conferiu torque dos prisioneiros."));
        mvc.perform(get("/api/pessoas/observacoes/{id}", obsId).session(login("capitao")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/pessoas/observacoes/{id}", obsId).session(login("gestor")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/pessoas/observacoes/{id}", obsId).session(login("colega-chassi")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/pessoas/observacoes/{id}", obsId).session(login("lidereletronica")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/pessoas/observacoes").session(login("lidereletronica")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", empty()));

        // Autor corrige enquanto lidera o Subsistema de referência, exigindo motivo e gravando histórico.
        mvc.perform(json(put("/api/pessoas/observacoes/{id}", obsId), """
                {"descricao":"Organizou bancada e conferiu torque de todos os prisioneiros."}
                """).session(login("liderchassi")))
                .andExpect(status().isBadRequest());

        mvc.perform(json(put("/api/pessoas/observacoes/{id}", obsId), """
                {"descricao":"Organizou bancada e aplicou 45 Nm nos prisioneiros.",
                 "motivo":"Especificar o valor do torque conferido"}
                """).session(login("liderchassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.descricao").value("Organizou bancada e aplicou 45 Nm nos prisioneiros."));

        mvc.perform(get("/api/pessoas/observacoes/{id}/historico", obsId).session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].descricaoAnterior").value("Organizou bancada e conferiu torque dos prisioneiros."))
                .andExpect(jsonPath("$[0].motivo").value("Especificar o valor do torque conferido"));

        // Autor perde acesso ao Subsistema Chassi (assume novo Líder e autor vira Membro na Eletrônica).
        long novoLider = usuario("novo-lider-chassi", Perfil.LIDER, chassi);
        jdbc.update("UPDATE subsistemas SET lider_usuario_id = ? WHERE id = ?", novoLider, chassi);
        jdbc.update("""
                UPDATE usuarios
                SET perfil_id = (SELECT id FROM perfis WHERE nome = 'MEMBRO'),
                    subsistema_id = ?
                WHERE id = ?""", eletronica, liderChassi);

        // Ex-autor perde consulta (404/oculto) e correção (403) mesmo sendo o autor original!
        mvc.perform(get("/api/pessoas/observacoes/{id}", obsId).session(login("liderchassi")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/pessoas/observacoes/{id}/historico", obsId).session(login("liderchassi")))
                .andExpect(status().isNotFound());
        mvc.perform(json(put("/api/pessoas/observacoes/{id}", obsId), """
                {"descricao":"Tentando editar após sair do Chassi","motivo":"Tentativa"}
                """).session(login("liderchassi")))
                .andExpect(status().isForbidden());

        // Novo Líder do Chassi passa a enxergar, mas Capitão/Gestor continuam podendo corrigir.
        mvc.perform(get("/api/pessoas/observacoes/{id}", obsId).session(login("novo-lider-chassi")))
                .andExpect(status().isOk());
        mvc.perform(json(put("/api/pessoas/observacoes/{id}", obsId), """
                {"descricao":"Organizou bancada e aplicou 45 Nm nos prisioneiros traseiros.",
                 "motivo":"Ajuste administrativo de clareza"}
                """).session(login("gestor")))
                .andExpect(status().isOk());

        mvc.perform(get("/api/pessoas/observacoes/{id}/historico", obsId).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }
}
