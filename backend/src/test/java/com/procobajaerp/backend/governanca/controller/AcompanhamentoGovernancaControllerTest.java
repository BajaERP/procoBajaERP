package com.procobajaerp.backend.governanca.controller;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.procobajaerp.backend.TesteDeIntegracao;
import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.governanca.service.RelogioGovernanca;

class AcompanhamentoGovernancaControllerTest extends TesteDeIntegracao {

    @Autowired
    private RelogioGovernanca relogio;

    private OffsetDateTime t0;
    private long membroId;

    @BeforeEach
    void cenarioBase() {
        t0 = OffsetDateTime.of(2026, 12, 22, 14, 0, 0, 0, ZoneOffset.UTC);
        relogio.fixar(t0);

        long capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        long gestor = usuario("gestor", Perfil.GESTOR, null);
        gestorFinanceiro(gestor, capitao);

        long chassi = subsistemaComLider("Chassi", "liderchassi");
        membroId = usuario("membro-chassi", Perfil.MEMBRO, chassi);
        usuario("orientador", Perfil.ORIENTADOR, null);
    }

    @AfterEach
    void restaurarRelogio() {
        relogio.restaurar();
    }

    @Test
    void acompanhaContasElegiveisCienciaSemAceiteDesativacaoReativacaoETrocaDeVigencia() throws Exception {
        // Cria Documento -> v1 RASCUNHO (acompanhamento em rascunho retorna 409).
        String docJson = mvc.perform(json(post("/api/governanca/documentos"), """
                {"titulo":"Regimento Interno","tipo":"REGIMENTO","conteudo":"Texto v1"}
                """).session(login("capitao")))
                .andReturn().getResponse().getContentAsString();
        long docId = ((Number) JsonPath.read(docJson, "$.id")).longValue();
        long v1Id = ((Number) JsonPath.read(docJson, "$.versoes[0].id")).longValue();

        mvc.perform(get("/api/governanca/versoes/{id}/acompanhamento", v1Id).session(login("capitao")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("RASCUNHO_SEM_ACOMPANHAMENTO"));

        // Publica v1 imediatamente (5 usuários ativos elegíveis).
        mvc.perform(post("/api/governanca/versoes/{id}/publicacao", v1Id).with(csrf()).session(login("capitao")))
                .andExpect(status().isOk());

        // Líder, Membro e Orientador recebem 403; Capitão e Gestor Financeiro acessam com sucesso.
        for (String naoAdmin : new String[] { "liderchassi", "membro-chassi", "orientador" }) {
            mvc.perform(get("/api/governanca/versoes/{id}/acompanhamento", v1Id).session(login(naoAdmin)))
                    .andExpect(status().isForbidden());
        }

        // capitão registra Aceite; liderchassi registra apenas Ciência (deve contar como pendente!).
        mvc.perform(post("/api/governanca/versoes/{id}/aceite", v1Id).with(csrf()).session(login("capitao")))
                .andExpect(status().isOk());
        mvc.perform(post("/api/governanca/versoes/{id}/ciencia", v1Id).with(csrf()).session(login("liderchassi")))
                .andExpect(status().isOk());
        mvc.perform(post("/api/governanca/versoes/{id}/aceite", v1Id).with(csrf()).session(login("membro-chassi")))
                .andExpect(status().isOk());

        mvc.perform(get("/api/governanca/versoes/{id}/acompanhamento", v1Id).session(login("gestor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totais.elegiveisAtivos").value(5))
                .andExpect(jsonPath("$.totais.cienciaRegistrada").value(3))
                .andExpect(jsonPath("$.totais.aceitesConcluidos").value(2))
                .andExpect(jsonPath("$.totais.cientesSemAceite").value(1))
                .andExpect(jsonPath("$.totais.pendentes").value(3))
                .andExpect(jsonPath("$.integrantesAtivos", hasSize(5)))
                .andExpect(jsonPath("$.historicoContasInativas", empty()));

        // Desativa membro-chassi: sai dos elegiveis ativos (4) e preserva aceite em historicoContasInativas!
        mvc.perform(post("/api/usuarios/{id}/desativacao", membroId).with(csrf()).session(login("capitao")))
                .andExpect(status().isOk());

        mvc.perform(get("/api/governanca/versoes/{id}/acompanhamento", v1Id).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totais.elegiveisAtivos").value(4))
                .andExpect(jsonPath("$.totais.aceitesConcluidos").value(1))
                .andExpect(jsonPath("$.totais.cientesSemAceite").value(1))
                .andExpect(jsonPath("$.totais.pendentes").value(3))
                .andExpect(jsonPath("$.integrantesAtivos", hasSize(4)))
                .andExpect(jsonPath("$.historicoContasInativas", hasSize(1)))
                .andExpect(jsonPath("$.historicoContasInativas[0].usuario.nome").value("membro-chassi"))
                .andExpect(jsonPath("$.historicoContasInativas[0].situacaoAceite").value("ACEITO"));

        // Reativa membro-chassi: volta para acompanhamento ativo (5) já com o Aceite anterior preservado!
        mvc.perform(post("/api/usuarios/{id}/reativacao", membroId).with(csrf()).session(login("capitao")))
                .andExpect(status().isOk());

        mvc.perform(get("/api/governanca/versoes/{id}/acompanhamento", v1Id).session(login("gestor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totais.elegiveisAtivos").value(5))
                .andExpect(jsonPath("$.totais.aceitesConcluidos").value(2))
                .andExpect(jsonPath("$.historicoContasInativas", empty()));

        // Troca de Vigência: publica v2 imediata em t0 + 1h -> v1 passa a ENCERRADA (0 pendentes) preservando confirmações anteriores!
        relogio.fixar(t0.plusHours(1));
        String v2Json = mvc.perform(json(post("/api/governanca/documentos/{id}/rascunhos", docId), """
                {"conteudo":"Regimento Interno v2"}
                """).session(login("capitao")))
                .andReturn().getResponse().getContentAsString();
        long v2Id = ((Number) JsonPath.read(v2Json, "$.id")).longValue();
        mvc.perform(post("/api/governanca/versoes/{id}/publicacao", v2Id).with(csrf()).session(login("capitao")))
                .andExpect(status().isOk());

        mvc.perform(get("/api/governanca/versoes/{id}/acompanhamento", v1Id).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacaoVigencia").value("ENCERRADA"))
                .andExpect(jsonPath("$.totais.elegiveisAtivos").value(0))
                .andExpect(jsonPath("$.totais.pendentes").value(0))
                .andExpect(jsonPath("$.totais.aceitesConcluidos").value(2))
                .andExpect(jsonPath("$.totais.cienciaRegistrada").value(3));

        mvc.perform(get("/api/governanca/versoes/{id}/acompanhamento", v2Id).session(login("gestor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacaoVigencia").value("VIGENTE"))
                .andExpect(jsonPath("$.totais.elegiveisAtivos").value(5))
                .andExpect(jsonPath("$.totais.pendentes").value(5));
    }
}
