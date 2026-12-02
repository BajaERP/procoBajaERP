package com.procobajaerp.backend.pessoas.controller;

import java.time.LocalDate;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.procobajaerp.backend.TesteDeIntegracao;
import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.shared.CalendarioConfig;

class DiarioAtividadeControllerTest extends TesteDeIntegracao {

    private LocalDate ontem;

    @BeforeEach
    void cenarioBase() {
        long capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        long gestor = usuario("gestor", Perfil.GESTOR, null);
        gestorFinanceiro(gestor, capitao);

        long chassi = subsistemaComLider("Chassi", "liderchassi");
        usuario("membro-chassi", Perfil.MEMBRO, chassi);
        usuario("outro-membro", Perfil.MEMBRO, chassi);
        usuario("orientador", Perfil.ORIENTADOR, null);

        ontem = LocalDate.now(CalendarioConfig.FUSO_DA_EQUIPE).minusDays(1);
    }

    @Test
    void controlaAutoriaUnicidadePrivacidadeDeRascunhoDevolucaoEReaberturaComHistoricoPreservado() throws Exception {
        // Orientador não acessa Diário (403).
        mvc.perform(get("/api/pessoas/diarios").session(login("orientador")))
                .andExpect(status().isForbidden());

        // Membro cria Diário retroativo sem presença validada -> nasce RASCUNHO.
        String criadoJson = mvc.perform(json(post("/api/pessoas/diarios"), """
                {"dataAtividade":"%s","descricao":"Manhã: corte de tubos; Noite: gabarito"}
                """.formatted(ontem)).session(login("membro-chassi")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("RASCUNHO"))
                .andExpect(jsonPath("$.ultimaVersaoEnviada").value(nullValue()))
                .andReturn().getResponse().getContentAsString();
        long diarioId = ((Number) JsonPath.read(criadoJson, "$.id")).longValue();

        // Unicidade por Membro e dia (409).
        mvc.perform(json(post("/api/pessoas/diarios"), """
                {"dataAtividade":"%s","descricao":"Outro relato no mesmo dia"}
                """.formatted(ontem)).session(login("membro-chassi")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("DIARIO_DUPLICADO"));

        // Rascunho inicial é privado: ausente da lista e 404 para Capitão/Gestor/outros.
        mvc.perform(get("/api/pessoas/diarios").session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", empty()));
        mvc.perform(get("/api/pessoas/diarios/{id}", diarioId).session(login("capitao")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/pessoas/diarios/{id}/historico", diarioId).session(login("gestor")))
                .andExpect(status().isNotFound());

        // Capitão e Gestor não podem editar texto de Diário de terceiros (403).
        mvc.perform(json(put("/api/pessoas/diarios/{id}", diarioId), """
                {"descricao":"Capitão tentando editar"}
                """).session(login("capitao")))
                .andExpect(status().isForbidden());

        // Autor edita rascunho e envia explicitamente (AGUARDANDO_VALIDACAO).
        mvc.perform(json(put("/api/pessoas/diarios/{id}", diarioId), """
                {"descricao":"Solda preliminar dos nós principais do santo antônio."}
                """).session(login("membro-chassi")))
                .andExpect(status().isOk());

        mvc.perform(post("/api/pessoas/diarios/{id}/envio", diarioId).with(csrfToken())
                        .session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AGUARDANDO_VALIDACAO"))
                .andExpect(jsonPath("$.ultimaVersaoEnviada").value("Solda preliminar dos nós principais do santo antônio."));

        // Enquanto aguarda validação, autor não altera texto (409); outro Membro não lê (403).
        mvc.perform(json(put("/api/pessoas/diarios/{id}", diarioId), """
                {"descricao":"Tentando burlar fila"}
                """).session(login("membro-chassi")))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/pessoas/diarios/{id}", diarioId).session(login("outro-membro")))
                .andExpect(status().isForbidden());

        // Gestor devolve com motivo obrigatório.
        mvc.perform(json(post("/api/pessoas/diarios/{id}/devolucao", diarioId), """
                {"motivo":"Detalhe quais ensaios não destrutivos foram executados."}
                """).session(login("gestor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DEVOLVIDO"))
                .andExpect(jsonPath("$.motivoUltimaDevolucao").value("Detalhe quais ensaios não destrutivos foram executados."));

        // Autor edita privadamente após devolução: Capitão/Gestor continuam vendo apenas a última versão enviada!
        mvc.perform(json(put("/api/pessoas/diarios/{id}", diarioId), """
                {"descricao":"Rascunho em edição após devolução: acrescentando líquido penetrante."}
                """).session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.descricao").value("Rascunho em edição após devolução: acrescentando líquido penetrante."))
                .andExpect(jsonPath("$.ultimaVersaoEnviada").value("Solda preliminar dos nós principais do santo antônio."));

        mvc.perform(get("/api/pessoas/diarios/{id}", diarioId).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.descricao").value("Solda preliminar dos nós principais do santo antônio."))
                .andExpect(jsonPath("$.ultimaVersaoEnviada").value("Solda preliminar dos nós principais do santo antônio."));

        // Reenvio pelo autor -> Capitão valida com comentário opcional.
        mvc.perform(post("/api/pessoas/diarios/{id}/envio", diarioId).with(csrfToken())
                        .session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AGUARDANDO_VALIDACAO"))
                .andExpect(jsonPath("$.ultimaVersaoEnviada").value("Rascunho em edição após devolução: acrescentando líquido penetrante."));

        mvc.perform(json(post("/api/pessoas/diarios/{id}/validacao", diarioId), """
                {"comentario":"Relato técnico bem detalhado."}
                """).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VALIDADO"))
                .andExpect(jsonPath("$.observacaoValidacao").value("Relato técnico bem detalhado."));

        // Reabertura de Diário validado com motivo obrigatório.
        mvc.perform(json(post("/api/pessoas/diarios/{id}/reabertura", diarioId), """
                {"motivo":"Faltou informar o lote da vareta ER70S-2."}
                """).session(login("gestor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REABERTO"))
                .andExpect(jsonPath("$.motivoUltimaReabertura").value("Faltou informar o lote da vareta ER70S-2."));

        // Nova edição privada após reabertura não vaza antes do reenvio.
        mvc.perform(json(put("/api/pessoas/diarios/{id}", diarioId), """
                {"descricao":"Rascunho privado pós-reabertura com lote ER70S-2."}
                """).session(login("membro-chassi")))
                .andExpect(status().isOk());

        mvc.perform(get("/api/pessoas/diarios/{id}", diarioId).session(login("gestor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.descricao").value("Rascunho em edição após devolução: acrescentando líquido penetrante."));

        // Reenvio e validação final sem comentário -> histórico completo preservado (6 eventos: envio, dev, reenvio, val, reabertura, reenvio, val).
        mvc.perform(post("/api/pessoas/diarios/{id}/envio", diarioId).with(csrfToken())
                        .session(login("membro-chassi")))
                .andExpect(status().isOk());
        mvc.perform(post("/api/pessoas/diarios/{id}/validacao", diarioId).with(csrfToken())
                        .session(login("gestor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VALIDADO"));

        mvc.perform(get("/api/pessoas/diarios/{id}/historico", diarioId).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(7)))
                .andExpect(jsonPath("$[0].versaoEnviada").value("Solda preliminar dos nós principais do santo antônio."))
                .andExpect(jsonPath("$[2].versaoEnviada").value("Rascunho em edição após devolução: acrescentando líquido penetrante."))
                .andExpect(jsonPath("$[5].versaoEnviada").value("Rascunho privado pós-reabertura com lote ER70S-2."));
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor csrfToken() {
        return org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf();
    }
}
