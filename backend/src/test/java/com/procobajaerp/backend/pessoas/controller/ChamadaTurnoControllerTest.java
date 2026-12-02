package com.procobajaerp.backend.pessoas.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.JsonPath;
import com.procobajaerp.backend.TesteDeIntegracao;
import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.shared.CalendarioConfig;

/** Chamada de turno em lote atômico, meia-noite, correção pré-validação e vínculo histórico (#74). */
class ChamadaTurnoControllerTest extends TesteDeIntegracao {

    private long capitao;
    private long gestor;
    private long chassi;
    private long eletronica;
    private long membroChassi;
    private long colegaChassi;
    private long membroEletronica;
    private LocalDate hoje;

    @BeforeEach
    void cenarioBase() {
        capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        gestor = usuario("gestor", Perfil.GESTOR, null);
        gestorFinanceiro(gestor, capitao);

        chassi = subsistemaComLider("Chassi", "liderchassi");
        eletronica = subsistemaComLider("Eletrônica", "lidereletronica");
        membroChassi = usuario("membro-chassi", Perfil.MEMBRO, chassi);
        colegaChassi = usuario("colega-chassi", Perfil.MEMBRO, chassi);
        membroEletronica = usuario("membro-eletronica", Perfil.MEMBRO, eletronica);
        usuario("orientador", Perfil.ORIENTADOR, null);

        hoje = LocalDate.now(CalendarioConfig.FUSO_DA_EQUIPE);
    }

    @Test
    void registraSomenteSelecionadosAceitaMeiaNoiteConsecutivosERejeitaLoteSemVazarOutroSubsistema()
            throws Exception {
        // Membro e Orientador não podem registrar chamada (403).
        mvc.perform(json(post("/api/pessoas/presencas/lote"), """
                {"dataRegistro":"%s","itens":[{"usuarioId":%d,"situacao":"PRESENTE"}]}
                """.formatted(hoje, membroChassi)).session(login("membro-chassi")))
                .andExpect(status().isForbidden());
        mvc.perform(json(post("/api/pessoas/presencas/lote"), """
                {"dataRegistro":"%s","itens":[{"usuarioId":%d,"situacao":"PRESENTE"}]}
                """.formatted(hoje, membroChassi)).session(login("orientador")))
                .andExpect(status().isForbidden());

        // Líder de Chassi envia lote com alguém de Eletrônica + JUSTIFICADA sem motivo -> atomicidade + sem vazamento!
        String erroLote = mvc.perform(json(post("/api/pessoas/presencas/lote"), """
                {"dataRegistro":"%s","turno":"TARDE",
                 "itens":[
                   {"usuarioId":%d,"situacao":"JUSTIFICADA"},
                   {"usuarioId":%d,"situacao":"PRESENTE"}
                 ]}
                """.formatted(hoje, membroChassi, membroEletronica)).session(login("liderchassi")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("LOTE_CHAMADA_INVALIDO"))
                .andExpect(jsonPath("$.itensInvalidos", hasSize(2)))
                .andExpect(jsonPath("$.itensInvalidos[0].codigo").value("JUSTIFICATIVA_OBRIGATORIA"))
                .andExpect(jsonPath("$.itensInvalidos[1].codigo").value("FORA_DO_ESCOPO"))
                .andReturn().getResponse().getContentAsString();
        assertThat(erroLote).doesNotContain("membro-eletronica").doesNotContain("Eletrônica");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM registros_presenca", Integer.class)).isZero();

        // Seleciona apenas membroChassi (colegaChassi fica sem lançamento) no turno TARDE (14:00-18:00),
        // e depois registra turno consecutivo NOITE (18:00-22:00) e MADRUGADA (22:00 -> 01:30 dia seguinte).
        String respTarde = mvc.perform(json(post("/api/pessoas/presencas/lote"), """
                {"dataRegistro":"%s","turno":"TARDE","horaInicioPadrao":"14:00","horaFimPadrao":"18:00",
                 "itens":[{"usuarioId":%d,"situacao":"PRESENTE","usarHorarioPadrao":true}]}
                """.formatted(hoje, membroChassi)).session(login("liderchassi")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].duracaoMinutos").value(240))
                .andReturn().getResponse().getContentAsString();
        long idTarde = ((Number) JsonPath.read(respTarde, "$[0].id")).longValue();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM registros_presenca WHERE usuario_id = ?",
                Integer.class, colegaChassi)).isZero();

        // Consecutivo 18:00-22:00 com PRESENTE sem horário para colegaChassi no mesmo lote.
        mvc.perform(json(post("/api/pessoas/presencas/lote"), """
                {"dataRegistro":"%s","turno":"NOITE",
                 "itens":[
                   {"usuarioId":%d,"situacao":"PRESENTE","horaInicio":"18:00","horaFim":"22:00"},
                   {"usuarioId":%d,"situacao":"PRESENTE"}
                 ]}
                """.formatted(hoje, membroChassi, colegaChassi)).session(login("liderchassi")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].duracaoMinutos").value(240))
                .andExpect(jsonPath("$[1].duracaoMinutos").value(0))
                .andExpect(jsonPath("$[1].horaInicio").value(nullValue()));

        // Turno que cruza a meia-noite sem dataSaida falha; com dataSaida = hoje + 1 passa (duracao = 210 min).
        mvc.perform(json(post("/api/pessoas/presencas/lote"), """
                {"dataRegistro":"%s","turno":"MADRUGADA",
                 "itens":[{"usuarioId":%d,"situacao":"PRESENTE","horaInicio":"22:00","horaFim":"01:30"}]}
                """.formatted(hoje, membroChassi)).session(login("liderchassi")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.itensInvalidos[0].codigo").value("HORARIO_INVALIDO"));

        mvc.perform(json(post("/api/pessoas/presencas/lote"), """
                {"dataRegistro":"%s","turno":"MADRUGADA",
                 "itens":[{"usuarioId":%d,"situacao":"PRESENTE","horaInicio":"22:00","horaFim":"01:30","dataSaida":"%s"}]}
                """.formatted(hoje, membroChassi, hoje.plusDays(1))).session(login("liderchassi")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].dataSaida").value(hoje.plusDays(1).toString()))
                .andExpect(jsonPath("$[0].duracaoMinutos").value(210));

        // Turno sobreposto (21:30-23:00 sobrepõe 22:00-01:30 e 18:00-22:00) rejeitado.
        mvc.perform(json(post("/api/pessoas/presencas/lote"), """
                {"dataRegistro":"%s","turno":"EXTRA",
                 "itens":[{"usuarioId":%d,"situacao":"PRESENTE","horaInicio":"21:30","horaFim":"23:00"}]}
                """.formatted(hoje, membroChassi)).session(login("liderchassi")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.itensInvalidos[0].codigo").value("TURNO_SOBREPOSTO"));

        // Líder do Chassi corrige registro de Chassi antes da Validação (vira JUSTIFICADA); Eletrônica recebe 403.
        mvc.perform(json(put("/api/pessoas/presencas/{id}", idTarde), """
                {"situacao":"JUSTIFICADA","justificativa":"Prova acadêmica","motivo":"Ajuste antes de validar"}
                """).session(login("lidereletronica")))
                .andExpect(status().isForbidden());

        mvc.perform(json(put("/api/pessoas/presencas/{id}", idTarde), """
                {"situacao":"JUSTIFICADA","justificativa":"Prova acadêmica","motivo":"Ajuste antes de validar"}
                """).session(login("liderchassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("JUSTIFICADA"))
                .andExpect(jsonPath("$.horaInicio").value(nullValue()));

        mvc.perform(get("/api/pessoas/presencas/{id}/historico", idTarde).session(login("liderchassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void aplicaVinculoHistoricoAposTransferenciaLacunaEmRevisaoECapitaoSemSubsistema() throws Exception {
        // 1) Transfere membroChassi de Chassi para Eletrônica usando a API real (gera log TRANSFERIDO).
        mvc.perform(json(post("/api/subsistemas/{id}/integrantes", eletronica), """
                {"usuarioId":%d}
                """.formatted(membroChassi)).session(login("capitao")))
                .andExpect(status().isOk());

        // Data retroativa anterior à transferência (hoje - 3 dias):
        // Líder de Eletrônica NÃO pode registrar (na época era de Chassi!), mas Líder de Chassi PODE completar a chamada!
        LocalDate antesDaTransf = hoje.minusDays(3);
        mvc.perform(json(post("/api/pessoas/presencas/lote"), """
                {"dataRegistro":"%s","itens":[{"usuarioId":%d,"situacao":"PRESENTE"}]}
                """.formatted(antesDaTransf, membroChassi)).session(login("lidereletronica")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.itensInvalidos[0].codigo").value("FORA_DO_ESCOPO"));

        mvc.perform(json(post("/api/pessoas/presencas/lote"), """
                {"dataRegistro":"%s","itens":[{"usuarioId":%d,"situacao":"PRESENTE","horaInicio":"18:00","horaFim":"21:00"}]}
                """.formatted(antesDaTransf, membroChassi)).session(login("liderchassi")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].subsistema.id").value((int) chassi))
                .andExpect(jsonPath("$[0].vinculoEmRevisao").value(false));

        // 2) Lacuna no histórico (data anterior à criação de colleague sem transferência anterior):
        // fica vinculoEmRevisao = true até Capitão/Gestor confirmar o Subsistema com justificativa.
        LocalDate antesDaCriacao = hoje.minusDays(15);
        String pendenteResp = mvc.perform(json(post("/api/pessoas/presencas/lote"), """
                {"dataRegistro":"%s","itens":[{"usuarioId":%d,"situacao":"AUSENTE","justificativa":"Sem retorno"}]}
                """.formatted(antesDaCriacao, colegaChassi)).session(login("gestor")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].vinculoEmRevisao").value(true))
                .andExpect(jsonPath("$[0].subsistema").value(nullValue()))
                .andReturn().getResponse().getContentAsString();
        long idRevisao = ((Number) JsonPath.read(pendenteResp, "$[0].id")).longValue();

        // Líder não pode confirmar vínculo (403); Gestor confirma com motivo obrigatório.
        mvc.perform(json(post("/api/pessoas/presencas/{id}/confirmar-vinculo", idRevisao), """
                {"subsistemaId":%d,"motivo":"Líder confirmou participação no período"}
                """.formatted(chassi)).session(login("liderchassi")))
                .andExpect(status().isForbidden());

        mvc.perform(json(post("/api/pessoas/presencas/{id}/confirmar-vinculo", idRevisao), """
                {"subsistemaId":%d,"motivo":"Comprovado em ata inicial da gestão"}
                """.formatted(chassi)).session(login("gestor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vinculoEmRevisao").value(false))
                .andExpect(jsonPath("$.subsistema.id").value((int) chassi))
                .andExpect(jsonPath("$.motivoConfirmacaoVinculo").value("Comprovado em ata inicial da gestão"));

        // 3) Presença do Capitão sem Subsistema registrada por Gestor (e bloqueada para Líder).
        mvc.perform(json(post("/api/pessoas/presencas/lote"), """
                {"dataRegistro":"%s","itens":[{"usuarioId":%d,"situacao":"PRESENTE","horaInicio":"18:00","horaFim":"20:00"}]}
                """.formatted(hoje, capitao)).session(login("gestor")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].subsistema").value(nullValue()))
                .andExpect(jsonPath("$[0].vinculoEmRevisao").value(false))
                .andExpect(jsonPath("$[0].validadoEm").value(nullValue()))
                .andExpect(jsonPath("$[0].registradoPor.id").value((int) gestor))
                .andExpect(jsonPath("$[0].registradoEm").value(notNullValue()));
    }
}
