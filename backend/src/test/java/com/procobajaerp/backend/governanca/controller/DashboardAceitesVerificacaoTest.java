package com.procobajaerp.backend.governanca.controller;

import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;

import com.jayway.jsonpath.JsonPath;
import com.procobajaerp.backend.TesteDeIntegracao;
import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.governanca.service.RelogioGovernanca;

/**
 * Verificação de contrato do cartão pessoal de Aceites Pendentes do Dashboard (#176) em
 * {@code GET /api/governanca/minhas-pendencias}: estado vazio, distinção {@code PENDENTE} vs
 * {@code CIENTE_PENDENTE_ACEITE}, exclusão de rascunhos/encerradas/aceitas e isolamento por usuário.
 */
class DashboardAceitesVerificacaoTest extends TesteDeIntegracao {

    @Autowired
    private RelogioGovernanca relogio;

    private OffsetDateTime t0;
    private long membroId;

    @BeforeEach
    void prepararCenario() {
        t0 = OffsetDateTime.of(2026, 12, 20, 12, 0, 0, 0, ZoneOffset.UTC);
        relogio.fixar(t0);

        usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        long chassiId = subsistemaComLider("Chassi", "liderchassi");
        membroId = usuario("membro-chassi", Perfil.MEMBRO, chassiId);
        usuario("membro-2", Perfil.MEMBRO, chassiId);
        usuario("orientador", Perfil.ORIENTADOR, null);
    }

    @AfterEach
    void restaurarRelogio() {
        relogio.restaurar();
    }

    @Test
    void consultaPessoalRetornaPendenciasCienciasSemAceiteEIsolaPorUsuario() throws Exception {
        MockHttpSession sessaoCapitao = login("capitao");
        MockHttpSession sessaoMembro1 = login("membro-chassi");
        MockHttpSession sessaoMembro2 = login("membro-2");
        MockHttpSession sessaoOrientador = login("orientador");

        // Sem sessão -> 401.
        mvc.perform(get("/api/governanca/minhas-pendencias"))
                .andExpect(status().isUnauthorized());

        // Sem documentos publicados -> lista vazia (totalPendentes = 0).
        mvc.perform(get("/api/governanca/minhas-pendencias").session(sessaoMembro1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPendentes").value(0))
                .andExpect(jsonPath("$.totalComCienciaSemAceite").value(0))
                .andExpect(jsonPath("$.itens", empty()));

        // Doc 1: Estatuto publicado VIGENTE (permanecerá PENDENTE para membro-chassi).
        String doc1 = mvc.perform(json(post("/api/governanca/documentos"), """
                {"titulo":"Estatuto Geral","tipo":"ESTATUTO","conteudo":"Conteúdo Estatuto v1"}
                """).session(sessaoCapitao))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long doc1Id = ((Number) JsonPath.read(doc1, "$.id")).longValue();
        long doc1V1Id = ((Number) JsonPath.read(doc1, "$.versoes[0].id")).longValue();
        mvc.perform(post("/api/governanca/versoes/{id}/publicacao", doc1V1Id).with(csrf()).session(sessaoCapitao))
                .andExpect(status().isOk());

        // Doc 2: Norma de Segurança publicada VIGENTE (terá ciência sem aceite para membro-chassi).
        String doc2 = mvc.perform(json(post("/api/governanca/documentos"), """
                {"titulo":"Norma Oficina","tipo":"NORMA","conteudo":"Conteúdo Norma v1"}
                """).session(sessaoCapitao))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long doc2Id = ((Number) JsonPath.read(doc2, "$.id")).longValue();
        long doc2V1Id = ((Number) JsonPath.read(doc2, "$.versoes[0].id")).longValue();
        mvc.perform(post("/api/governanca/versoes/{id}/publicacao", doc2V1Id).with(csrf()).session(sessaoCapitao))
                .andExpect(status().isOk());

        // Doc 3: Termo publicado VIGENTE e depois encerrado -> não deve aparecer como pendência.
        String doc3 = mvc.perform(json(post("/api/governanca/documentos"), """
                {"titulo":"Regra Antiga","tipo":"POLITICA","conteudo":"Regra v1"}
                """).session(sessaoCapitao))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long doc3V1Id = ((Number) JsonPath.read(doc3, "$.versoes[0].id")).longValue();
        mvc.perform(post("/api/governanca/versoes/{id}/publicacao", doc3V1Id).with(csrf()).session(sessaoCapitao))
                .andExpect(status().isOk());
        relogio.fixar(t0.plusMinutes(5));
        mvc.perform(json(post("/api/governanca/versoes/{id}/encerramento", doc3V1Id), """
                {"motivo":"Substituída antes da adesão"}
                """).session(sessaoCapitao))
                .andExpect(status().isOk());

        // Doc 4: Rascunho não publicado -> nunca entra em pendências.
        mvc.perform(json(post("/api/governanca/documentos"), """
                {"titulo":"Rascunho Interno","tipo":"COMUNICADO","conteudo":"Ainda em edição"}
                """).session(sessaoCapitao))
                .andExpect(status().isCreated());

        // Outro usuário (membro-2) aceita ambos Doc 1 e Doc 2 -> não quita membro-chassi!
        mvc.perform(post("/api/governanca/versoes/{id}/aceite", doc1V1Id).with(csrf()).session(sessaoMembro2))
                .andExpect(status().isOk());
        mvc.perform(post("/api/governanca/versoes/{id}/aceite", doc2V1Id).with(csrf()).session(sessaoMembro2))
                .andExpect(status().isOk());

        mvc.perform(get("/api/governanca/minhas-pendencias").session(sessaoMembro2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPendentes").value(0))
                .andExpect(jsonPath("$.itens", empty()));

        // membro-chassi registra apenas ciência no Doc 2.
        relogio.fixar(t0.plusMinutes(10));
        mvc.perform(post("/api/governanca/versoes/{id}/ciencia", doc2V1Id).with(csrf()).session(sessaoMembro1))
                .andExpect(status().isOk());

        // Consulta pessoal de membro-chassi distingue PENDENTE (Doc 1) de CIENTE_PENDENTE_ACEITE (Doc 2).
        mvc.perform(get("/api/governanca/minhas-pendencias").session(sessaoMembro1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPendentes").value(2))
                .andExpect(jsonPath("$.totalComCienciaSemAceite").value(1))
                .andExpect(jsonPath("$.itens", hasSize(2)))
                .andExpect(jsonPath("$.itens[0].versaoId").value((int) doc1V1Id))
                .andExpect(jsonPath("$.itens[0].situacaoAceite").value("PENDENTE"))
                .andExpect(jsonPath("$.itens[0].referenciaAbertura")
                        .value("/governanca/documentos/" + doc1Id + "?versao=" + doc1V1Id))
                .andExpect(jsonPath("$.itens[1].versaoId").value((int) doc2V1Id))
                .andExpect(jsonPath("$.itens[1].situacaoAceite").value("CIENTE_PENDENTE_ACEITE"))
                .andExpect(jsonPath("$.itens[1].referenciaAbertura")
                        .value("/governanca/documentos/" + doc2Id + "?versao=" + doc2V1Id));

        // Após aceitar Doc 1, resta apenas Doc 2 com ciência pendente de aceite.
        mvc.perform(post("/api/governanca/versoes/{id}/aceite", doc1V1Id).with(csrf()).session(sessaoMembro1))
                .andExpect(status().isOk());

        mvc.perform(get("/api/governanca/minhas-pendencias").session(sessaoMembro1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPendentes").value(1))
                .andExpect(jsonPath("$.totalComCienciaSemAceite").value(1))
                .andExpect(jsonPath("$.itens[0].versaoId").value((int) doc2V1Id));

        // Orientador ativo consulta suas próprias pendências (isoladas das confirmações de membros).
        mvc.perform(get("/api/governanca/minhas-pendencias").session(sessaoOrientador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPendentes").value(2))
                .andExpect(jsonPath("$.totalComCienciaSemAceite").value(0));

        // Usuário desativado perde acesso autenticado à rota (401 pelo filtro de sessão).
        jdbc.update("UPDATE usuarios SET ativo = false WHERE id = ?", membroId);
        mvc.perform(get("/api/governanca/minhas-pendencias").session(sessaoMembro1))
                .andExpect(status().isUnauthorized());
    }
}
