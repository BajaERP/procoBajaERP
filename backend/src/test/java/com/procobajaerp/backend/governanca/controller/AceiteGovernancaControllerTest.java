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
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.procobajaerp.backend.TesteDeIntegracao;
import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.governanca.service.RelogioGovernanca;

class AceiteGovernancaControllerTest extends TesteDeIntegracao {

    @Autowired
    private RelogioGovernanca relogio;

    private OffsetDateTime t0;
    private long membro2Id;
    private long chassiId;

    @BeforeEach
    void cenarioBase() {
        t0 = OffsetDateTime.of(2026, 12, 20, 12, 0, 0, 0, ZoneOffset.UTC);
        relogio.fixar(t0);

        long capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        long gestor = usuario("gestor", Perfil.GESTOR, null);
        gestorFinanceiro(gestor, capitao);

        chassiId = subsistema("Chassi");
        long liderId = usuario("liderchassi", Perfil.LIDER, chassiId);
        jdbc.update("UPDATE subsistemas SET lider_usuario_id = ?, ativo = true WHERE id = ?", liderId, chassiId);

        usuario("membro-chassi", Perfil.MEMBRO, chassiId);
        membro2Id = usuario("membro-2", Perfil.MEMBRO, chassiId);
        usuario("orientador", Perfil.ORIENTADOR, null);
    }

    @AfterEach
    void restaurarRelogio() {
        relogio.restaurar();
    }

    @Test
    void registraCienciaEAceiteComIdempotenciaAntecipacaoIngressoReativacaoEEncerramento() throws Exception {
        // 1) Publica Estatuto v1 (VIGENTE) e Manual v1 (FUTURA para t0 + 7d).
        String doc1 = mvc.perform(json(post("/api/governanca/documentos"), """
                {"titulo":"Estatuto","tipo":"ESTATUTO","conteudo":"Estatuto v1"}
                """).session(login("capitao")))
                .andReturn().getResponse().getContentAsString();
        long estatutoDocId = ((Number) JsonPath.read(doc1, "$.id")).longValue();
        long estatutoV1Id = ((Number) JsonPath.read(doc1, "$.versoes[0].id")).longValue();
        mvc.perform(post("/api/governanca/versoes/{id}/publicacao", estatutoV1Id).with(csrf()).session(login("capitao")))
                .andExpect(status().isOk());

        String doc2 = mvc.perform(json(post("/api/governanca/documentos"), """
                {"titulo":"Manual Futuro","tipo":"NORMA","conteudo":"Manual v1 futuro"}
                """).session(login("capitao")))
                .andReturn().getResponse().getContentAsString();
        long manualV1Id = ((Number) JsonPath.read(doc2, "$.versoes[0].id")).longValue();
        OffsetDateTime inicioFuturo = t0.plusDays(7);
        mvc.perform(json(post("/api/governanca/versoes/{id}/publicacao", manualV1Id), """
                {"vigenciaInicio":"%s"}
                """.formatted(inicioFuturo)).session(login("capitao")))
                .andExpect(status().isOk());

        // Pendência pessoal não bloqueia o acesso às demais rotas do ERP!
        mvc.perform(get("/api/subsistemas").session(login("membro-chassi")))
                .andExpect(status().isOk());

        mvc.perform(get("/api/governanca/minhas-pendencias").session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPendentes").value(2))
                .andExpect(jsonPath("$.totalComCienciaSemAceite").value(0))
                .andExpect(jsonPath("$.itens[0].referenciaAbertura")
                        .value("/governanca/documentos/" + estatutoDocId + "?versao=" + estatutoV1Id));

        // 2) Ciência isolada em t0 + 1h mantém pendência aberta e preserva cienciaEm em repetições e no Aceite posterior.
        relogio.fixar(t0.plusHours(1));
        String ciencia1 = mvc.perform(post("/api/governanca/versoes/{id}/ciencia", estatutoV1Id)
                        .with(csrf()).session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacaoAceite").value("CIENTE_PENDENTE_ACEITE"))
                .andExpect(jsonPath("$.cienciaEm").value(notNullValue()))
                .andExpect(jsonPath("$.aceiteEm").value(nullValue()))
                .andReturn().getResponse().getContentAsString();
        String cienciaOriginal = JsonPath.read(ciencia1, "$.cienciaEm");

        mvc.perform(get("/api/governanca/minhas-pendencias").session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPendentes").value(2))
                .andExpect(jsonPath("$.totalComCienciaSemAceite").value(1));

        relogio.fixar(t0.plusHours(2));
        mvc.perform(post("/api/governanca/versoes/{id}/ciencia", estatutoV1Id)
                        .with(csrf()).session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cienciaEm").value(cienciaOriginal));

        String aceite1 = mvc.perform(post("/api/governanca/versoes/{id}/aceite", estatutoV1Id)
                        .with(csrf()).session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacaoAceite").value("ACEITO"))
                .andExpect(jsonPath("$.cienciaEm").value(cienciaOriginal))
                .andExpect(jsonPath("$.aceiteEm").value(notNullValue()))
                .andReturn().getResponse().getContentAsString();
        String aceiteOriginal = JsonPath.read(aceite1, "$.aceiteEm");

        relogio.fixar(t0.plusHours(3));
        mvc.perform(post("/api/governanca/versoes/{id}/aceite", estatutoV1Id)
                        .with(csrf()).session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cienciaEm").value(cienciaOriginal))
                .andExpect(jsonPath("$.aceiteEm").value(aceiteOriginal));

        // Aceite antecipado em Versão FUTURA segue válido quando entra em vigor.
        mvc.perform(post("/api/governanca/versoes/{id}/aceite", manualV1Id)
                        .with(csrf()).session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacaoVigencia").value("FUTURA"))
                .andExpect(jsonPath("$.situacaoAceite").value("ACEITO"));

        mvc.perform(get("/api/governanca/minhas-pendencias").session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPendentes").value(0));

        // 3) Novo integrante criado após a publicação recebe apenas VIGENTE agora e passa a receber FUTURA ao entrar em vigor!
        usuario("novato", Perfil.MEMBRO, chassiId);
        mvc.perform(get("/api/governanca/minhas-pendencias").session(login("novato")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPendentes").value(1))
                .andExpect(jsonPath("$.itens[0].versaoId").value(estatutoV1Id));

        // 4) Desativação e reativação de conta (membro-2): aceitou Estatuto, não aceitou Manual futuro -> ao reativar exige apenas vigentes, não futura até vigência!
        mvc.perform(post("/api/governanca/versoes/{id}/aceite", estatutoV1Id)
                        .with(csrf()).session(login("membro-2")))
                .andExpect(status().isOk());
        mvc.perform(post("/api/usuarios/{id}/desativacao", membro2Id).with(csrf()).session(login("capitao")))
                .andExpect(status().isOk());
        mvc.perform(post("/api/usuarios/{id}/reativacao", membro2Id).with(csrf()).session(login("capitao")))
                .andExpect(status().isOk());
        // Logo após reativação (Manual ainda FUTURA): 0 pendentes; Estatuto segue aceito e Manual só entra quando vigorar.
        mvc.perform(get("/api/governanca/minhas-pendencias").session(login("membro-2")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPendentes").value(0));

        // Avança relógio até inicioFuturo: novato vê ambas (2), membro-2 passa a ver Manual Futuro (1) mantendo Estatuto ACEITO, e membro-chassi já está ACEITO nele!
        relogio.fixar(inicioFuturo);
        mvc.perform(get("/api/governanca/minhas-pendencias").session(login("membro-2")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPendentes").value(1))
                .andExpect(jsonPath("$.itens[0].versaoId").value(manualV1Id));
        mvc.perform(get("/api/governanca/minhas-pendencias").session(login("novato")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPendentes").value(2));
        mvc.perform(get("/api/governanca/versoes/{id}/comprovante", manualV1Id).session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacaoVigencia").value("VIGENTE"))
                .andExpect(jsonPath("$.situacaoAceite").value("ACEITO"));

        // 5) Encerramento sem substituta retira das pendências atuais, bloqueia novas confirmações (409) e preserva comprovante!
        mvc.perform(json(post("/api/governanca/versoes/{id}/encerramento", estatutoV1Id), """
                {"motivo":"Substituído pela diretoria"}
                """).session(login("capitao")))
                .andExpect(status().isOk());

        mvc.perform(get("/api/governanca/minhas-pendencias").session(login("novato")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPendentes").value(1));
        mvc.perform(post("/api/governanca/versoes/{id}/aceite", estatutoV1Id).with(csrf()).session(login("novato")))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/governanca/versoes/{id}/comprovante", estatutoV1Id).session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacaoVigencia").value("ENCERRADA"))
                .andExpect(jsonPath("$.situacaoAceite").value("ACEITO"))
                .andExpect(jsonPath("$.aceiteEm").value(aceiteOriginal));
        mvc.perform(get("/api/governanca/meus-aceites").session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }
}
