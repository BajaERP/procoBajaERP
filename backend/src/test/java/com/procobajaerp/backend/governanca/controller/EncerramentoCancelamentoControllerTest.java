package com.procobajaerp.backend.governanca.controller;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.procobajaerp.backend.TesteDeIntegracao;
import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.governanca.service.RelogioGovernanca;

class EncerramentoCancelamentoControllerTest extends TesteDeIntegracao {

    @Autowired
    private RelogioGovernanca relogio;

    private OffsetDateTime t0;

    @BeforeEach
    void cenarioBase() {
        t0 = OffsetDateTime.of(2026, 12, 15, 10, 0, 0, 0, ZoneOffset.UTC);
        relogio.fixar(t0);

        long capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        long gestor = usuario("gestor", Perfil.GESTOR, null);
        gestorFinanceiro(gestor, capitao);

        long chassi = subsistemaComLider("Chassi", "liderchassi");
        usuario("membro-chassi", Perfil.MEMBRO, chassi);
        usuario("orientador", Perfil.ORIENTADOR, null);
    }

    @AfterEach
    void restaurarRelogio() {
        relogio.restaurar();
    }

    @Test
    void encerraVigenciaSemSubstitutaECancelaVersaoFuturaConservandoVigenciaAnterior() throws Exception {
        // Capitão cria Documento e publica v1 imediatamente em t0.
        String docJson = mvc.perform(json(post("/api/governanca/documentos"), """
                {"titulo":"Manual de Segurança","tipo":"NORMA","conteudo":"Texto v1"}
                """).session(login("capitao")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long docId = ((Number) JsonPath.read(docJson, "$.id")).longValue();
        long v1Id = ((Number) JsonPath.read(docJson, "$.versoes[0].id")).longValue();

        mvc.perform(post("/api/governanca/versoes/{id}/publicacao", v1Id).with(csrf()).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacaoVigencia").value("VIGENTE"));

        // Prepara v2 futura para t0 + 7d.
        relogio.fixar(t0.plusHours(2));
        String v2Json = mvc.perform(json(post("/api/governanca/documentos/{id}/rascunhos", docId), """
                {"conteudo":"Texto v2 futuro"}
                """).session(login("capitao")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long v2Id = ((Number) JsonPath.read(v2Json, "$.id")).longValue();

        OffsetDateTime futuro = t0.plusDays(7);
        mvc.perform(json(post("/api/governanca/versoes/{id}/publicacao", v2Id), """
                {"vigenciaInicio":"%s"}
                """.formatted(futuro)).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacaoVigencia").value("FUTURA"));

        // Gestor e perfis comuns não cancelam nem encerram (403); cancelamento em v1 vigente falha (409).
        for (String ator : new String[] { "gestor", "liderchassi", "membro-chassi", "orientador" }) {
            mvc.perform(json(post("/api/governanca/versoes/{id}/cancelamento", v2Id), """
                    {"motivo":"Sem permissão"}
                    """).session(login(ator)))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(json(post("/api/governanca/versoes/{id}/cancelamento", v1Id), """
                {"motivo":"Já vigente"}
                """).session(login("capitao")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("ESTADO_INCOMPATIVEL"));

        // Antes de futuro, Capitão cancela v2 futura com justificativa obrigatória -> v1 recupera vigenciaFim = null!
        mvc.perform(json(post("/api/governanca/versoes/{id}/cancelamento", v2Id), """
                {"motivo":"Revisão jurídica pendente"}
                """).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacaoVigencia").value("CANCELADA"))
                .andExpect(jsonPath("$.motivoFim").value("Revisão jurídica pendente"));

        // Mesmo avançando o relógio para depois da data que seria futura, v1 segue VIGENTE!
        relogio.fixar(futuro.plusDays(1));
        mvc.perform(get("/api/governanca/documentos/{id}/vigente", docId).session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(v1Id))
                .andExpect(jsonPath("$.vigenciaFim").value(nullValue()));

        // Após entrada em vigor imaginária, cancelar v2 já cancelada falha com 409 mantendo estado.
        mvc.perform(json(post("/api/governanca/versoes/{id}/cancelamento", v2Id), """
                {"motivo":"Repetido"}
                """).session(login("capitao")))
                .andExpect(status().isConflict());

        // Encerrar v1 sem substituta exige justificativa e tira Documento de vigência (/vigente -> 404).
        mvc.perform(json(post("/api/governanca/versoes/{id}/encerramento", v1Id), """
                {"motivo":"Norma revogada pela diretoria"}
                """).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacaoVigencia").value("ENCERRADA"))
                .andExpect(jsonPath("$.motivoFim").value("Norma revogada pela diretoria"));

        mvc.perform(get("/api/governanca/documentos/{id}/vigente", docId).session(login("membro-chassi")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/governanca/documentos/{id}", docId).session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.versoes", org.hamcrest.Matchers.hasSize(2)));
    }
}
