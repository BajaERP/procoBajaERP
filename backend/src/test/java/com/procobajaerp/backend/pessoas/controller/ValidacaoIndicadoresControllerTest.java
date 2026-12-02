package com.procobajaerp.backend.pessoas.controller;

import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

/** Validação em lote, correção pós-validação, indicadores de Frequência vs Carga horária e escopos (#102). */
class ValidacaoIndicadoresControllerTest extends TesteDeIntegracao {

    private long capitao;
    private long gestor;
    private long chassi;
    private long eletronica;
    private long membroChassi;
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
        membroEletronica = usuario("membro-eletronica", Perfil.MEMBRO, eletronica);
        usuario("orientador", Perfil.ORIENTADOR, null);

        hoje = LocalDate.now(CalendarioConfig.FUSO_DA_EQUIPE);
        jdbc.update("UPDATE usuarios SET criado_em = now() - interval '5 days' WHERE id = ?", membroChassi);
    }

    @Test
    void validaEmLoteAtomicoCalculaFrequenciaECargaHorariaECorrigePosValidacao() throws Exception {
        // Sem registros validados -> "Sem dados para calcular".
        mvc.perform(get("/api/pessoas/indicadores").session(login("gestor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumoEquipe.possuiDadosElegiveis").value(false))
                .andExpect(jsonPath("$.resumoEquipe.frequenciaPercentual").value(nullValue()))
                .andExpect(jsonPath("$.resumoEquipe.mensagemFrequencia").value("Sem dados para calcular"));

        // Registra lote com:
        // 1) gestor: PRESENTE 22:00 -> 01:00 (180 min no dia hoje, turno que cruza meia-noite)
        // 2) membroChassi (dia hoje): PRESENTE sem horários (conta na Frequência, 0 min na Carga horária)
        // 3) membroChassi (dia hoje - 1): AUSENTE
        // 4) membroEletronica (dia hoje): JUSTIFICADA (separada da Frequência)
        // 5) membroChassi (dia hoje - 15): lacuna vinculoEmRevisao = true (impede validação em lote até confirmação)
        String loteHoje = mvc.perform(json(post("/api/pessoas/presencas/lote"), """
                {"dataRegistro":"%s","turno":"MADRUGADA",
                 "itens":[
                   {"usuarioId":%d,"situacao":"PRESENTE","horaInicio":"22:00","horaFim":"01:00","dataSaida":"%s"},
                   {"usuarioId":%d,"situacao":"PRESENTE"},
                   {"usuarioId":%d,"situacao":"JUSTIFICADA","justificativa":"Seminário acadêmico"}
                 ]}
                """.formatted(hoje, gestor, hoje.plusDays(1), membroChassi, membroEletronica)).session(login("capitao")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long idGestor = ((Number) JsonPath.read(loteHoje, "$[0].id")).longValue();
        long idMembroPres = ((Number) JsonPath.read(loteHoje, "$[1].id")).longValue();
        long idEletrJust = ((Number) JsonPath.read(loteHoje, "$[2].id")).longValue();

        String loteOntem = mvc.perform(json(post("/api/pessoas/presencas/lote"), """
                {"dataRegistro":"%s","itens":[{"usuarioId":%d,"situacao":"AUSENTE","justificativa":"Faltou sem aviso"}]}
                """.formatted(hoje.minusDays(1), membroChassi)).session(login("liderchassi")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long idMembroAus = ((Number) JsonPath.read(loteOntem, "$[0].id")).longValue();

        String loteLacuna = mvc.perform(json(post("/api/pessoas/presencas/lote"), """
                {"dataRegistro":"%s","itens":[{"usuarioId":%d,"situacao":"PRESENTE"}]}
                """.formatted(hoje.minusDays(15), membroChassi)).session(login("capitao")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long idLacuna = ((Number) JsonPath.read(loteLacuna, "$[0].id")).longValue();

        // Líder e Membro não podem validar (403).
        mvc.perform(json(post("/api/pessoas/presencas/validacao"), """
                {"ids":[%d]}
                """.formatted(idMembroPres)).session(login("liderchassi")))
                .andExpect(status().isForbidden());

        // Lote de validação contendo idLacuna (vinculoEmRevisao = true) falha atomicamente sem validar ninguém!
        mvc.perform(json(post("/api/pessoas/presencas/validacao"), """
                {"ids":[%d,%d,%d]}
                """.formatted(idGestor, idMembroPres, idLacuna)).session(login("gestor")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("LOTE_VALIDACAO_INVALIDO"));

        mvc.perform(get("/api/pessoas/presencas/{id}", idGestor).session(login("gestor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.validado").value(false));

        // Valida em lote os 4 elegíveis (inclusive próprio registro de Gestor!).
        mvc.perform(json(post("/api/pessoas/presencas/validacao"), """
                {"ids":[%d,%d,%d,%d],"observacao":"Conferido pelo Gestor"}
                """.formatted(idGestor, idMembroPres, idEletrJust, idMembroAus)).session(login("gestor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].validado").value(true));

        // Indicadores no período [hoje-1, hoje]:
        // Presentes = 2 (idGestor 180m + idMembroPres 0m), Ausentes = 1, Justificadas = 1, Elegiveis = 3 -> 66.67%, 180 min!
        mvc.perform(get("/api/pessoas/indicadores?inicio=%s&fim=%s".formatted(hoje.minusDays(1), hoje))
                        .session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumoEquipe.presentesValidadas").value(2))
                .andExpect(jsonPath("$.resumoEquipe.ausentesValidadas").value(1))
                .andExpect(jsonPath("$.resumoEquipe.justificadasValidadas").value(1))
                .andExpect(jsonPath("$.resumoEquipe.elegiveisFrequencia").value(3))
                .andExpect(jsonPath("$.resumoEquipe.frequenciaPercentual").value(66.67))
                .andExpect(jsonPath("$.resumoEquipe.totalMinutosValidados").value(180))
                .andExpect(jsonPath("$.resumoEquipe.presentesSemHorarioValidadas").value(1));

        // Escopo do Orientador: consulta apenas agregados da equipe e Subsistemas ativos (403 em /presencas e em usuarioId).
        mvc.perform(get("/api/pessoas/presencas").session(login("orientador")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/pessoas/indicadores?usuarioId=" + membroChassi).session(login("orientador")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/pessoas/indicadores").session(login("orientador")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumoEquipe.presentesValidadas").value(2))
                .andExpect(jsonPath("$.porSubsistema", hasSize(2)))
                .andExpect(jsonPath("$.porIntegrante", empty()));

        // Escopo do Líder (apenas Chassi) e do Membro (apenas próprio).
        mvc.perform(get("/api/pessoas/presencas").session(login("liderchassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get("/api/pessoas/presencas").session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));

        // Líder não pode corrigir registro validado (403); Capitão corrige idMembroAus -> volta à fila e sai dos indicadores!
        mvc.perform(json(post("/api/pessoas/presencas/{id}/correcao", idMembroAus), """
                {"situacao":"PRESENTE","horaInicio":"19:00","horaFim":"22:00","motivo":"Assinou lista física depois"}
                """).session(login("liderchassi")))
                .andExpect(status().isForbidden());

        mvc.perform(json(post("/api/pessoas/presencas/{id}/correcao", idMembroAus), """
                {"situacao":"PRESENTE","horaInicio":"19:00","horaFim":"22:00","motivo":"Conferido na lista física"}
                """).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.validado").value(false))
                .andExpect(jsonPath("$.duracaoMinutos").value(180));

        // Enquanto não revalidado, saiu dos indicadores (2 presentes, 0 ausentes -> 100.00%, ainda 180 min).
        mvc.perform(get("/api/pessoas/indicadores?inicio=%s&fim=%s".formatted(hoje.minusDays(1), hoje))
                        .session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumoEquipe.presentesValidadas").value(2))
                .andExpect(jsonPath("$.resumoEquipe.ausentesValidadas").value(0))
                .andExpect(jsonPath("$.resumoEquipe.totalMinutosValidados").value(180));

        // Revalida -> volta aos indicadores (3 presentes, 0 ausentes, 360 min!).
        mvc.perform(json(post("/api/pessoas/presencas/validacao"), """
                {"ids":[%d]}
                """.formatted(idMembroAus)).session(login("capitao")))
                .andExpect(status().isOk());

        mvc.perform(get("/api/pessoas/indicadores?inicio=%s&fim=%s".formatted(hoje.minusDays(1), hoje))
                        .session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumoEquipe.presentesValidadas").value(3))
                .andExpect(jsonPath("$.resumoEquipe.totalMinutosValidados").value(360));

        // Histórico preserva criação, validação, correção pós-validação e revalidação.
        mvc.perform(get("/api/pessoas/presencas/{id}/historico", idMembroAus).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[2].acao").value("CORRIGIDA_POS_VALIDACAO"))
                .andExpect(jsonPath("$[2].motivo").value("Conferido na lista física"))
                .andExpect(jsonPath("$[2].dadosAnterioresJson").value(notNullValue()));
    }
}
