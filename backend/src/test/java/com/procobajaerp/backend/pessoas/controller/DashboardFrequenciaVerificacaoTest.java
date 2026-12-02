package com.procobajaerp.backend.pessoas.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import com.jayway.jsonpath.JsonPath;
import com.procobajaerp.backend.RelogioDeTeste;
import com.procobajaerp.backend.TesteDeIntegracao;
import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.shared.CalendarioConfig;

/**
 * Verificação de contrato do cartão de Frequência e Carga Horária do Dashboard (#154): recorte padrão do mês
 * civil corrente, filtro explícito por {@code mes=AAAA-MM}, validação 422 de mês inválido e proteção de escopo
 * agregado para Orientador.
 */
class DashboardFrequenciaVerificacaoTest extends TesteDeIntegracao {

    @TestConfiguration
    static class RelogioFixo {
        @Bean
        @Primary
        RelogioDeTeste relogioDeTeste() {
            return new RelogioDeTeste(Instant.parse("2026-11-18T15:00:00Z"), CalendarioConfig.FUSO_DA_EQUIPE);
        }
    }

    private long capitao;
    private long chassi;
    private long subInativo;
    private long membroChassi;
    private long membroInativo;

    @BeforeEach
    void prepararCenario() {
        capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        long gestor = usuario("gestor", Perfil.GESTOR, null);
        gestorFinanceiro(gestor, capitao);

        chassi = subsistemaComLider("Chassi", "liderchassi");
        subInativo = subsistema("Aerodinâmica");
        membroChassi = usuario("membro-chassi", Perfil.MEMBRO, chassi);
        membroInativo = usuario("membro-aero", Perfil.MEMBRO, subInativo);
        usuario("orientador", Perfil.ORIENTADOR, null);

        jdbc.update("UPDATE usuarios SET criado_em = '2026-01-01T00:00:00Z'");
    }

    @Test
    void consultaMensalPadraoFiltroPorMesErro422EPrivacidadeDoOrientador() throws Exception {
        // Outubro (2026-10): 1 PRESENTE (120 min) validada.
        String loteOutubro = mvc.perform(json(post("/api/pessoas/presencas/lote"), """
                {"dataRegistro":"2026-10-15","turno":"TARDE",
                 "itens":[{"usuarioId":%d,"situacao":"PRESENTE","horaInicio":"14:00","horaFim":"16:00"}]}
                """.formatted(membroChassi)).session(login("capitao")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long idOutubro = ((Number) JsonPath.read(loteOutubro, "$[0].id")).longValue();

        // Novembro (2026-11, mês corrente pelo relógio fixo):
        // 1) membroChassi presente 19:00-22:00 (180 min) - validado
        // 2) membroChassi ausente - validado
        // 3) membroInativo justificado com texto confidencial - validado (subsistema inativo)
        String loteNov1 = mvc.perform(json(post("/api/pessoas/presencas/lote"), """
                {"dataRegistro":"2026-11-10","turno":"NOITE",
                 "itens":[
                   {"usuarioId":%d,"situacao":"PRESENTE","horaInicio":"19:00","horaFim":"22:00"},
                   {"usuarioId":%d,"situacao":"JUSTIFICADA","justificativa":"Motivo médico confidencial"}
                 ]}
                """.formatted(membroChassi, membroInativo)).session(login("capitao")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long idNovPres = ((Number) JsonPath.read(loteNov1, "$[0].id")).longValue();
        long idNovJust = ((Number) JsonPath.read(loteNov1, "$[1].id")).longValue();

        String loteNov2 = mvc.perform(json(post("/api/pessoas/presencas/lote"), """
                {"dataRegistro":"2026-11-12","turno":"NOITE",
                 "itens":[{"usuarioId":%d,"situacao":"AUSENTE","justificativa":"Viagem particular"}]}
                """.formatted(membroChassi)).session(login("capitao")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long idNovAus = ((Number) JsonPath.read(loteNov2, "$[0].id")).longValue();

        // Chamada NÃO validada em 2026-11 não deve entrar nos indicadores.
        mvc.perform(json(post("/api/pessoas/presencas/lote"), """
                {"dataRegistro":"2026-11-18","turno":"NOITE",
                 "itens":[{"usuarioId":%d,"situacao":"PRESENTE","horaInicio":"18:00","horaFim":"20:00"}]}
                """.formatted(membroChassi)).session(login("capitao")))
                .andExpect(status().isCreated());

        mvc.perform(json(post("/api/pessoas/presencas/validacao"), """
                {"ids":[%d,%d,%d,%d]}
                """.formatted(idOutubro, idNovPres, idNovJust, idNovAus)).session(login("gestor")))
                .andExpect(status().isOk());

        // Sem parâmetros -> padrão mês civil corrente (2026-11-01 a 2026-11-30).
        // Elegíveis: 1 PRESENTE + 1 AUSENTE = 2 -> 50.00%, 180 min; 1 JUSTIFICADA. Outubro excluído.
        mvc.perform(get("/api/pessoas/indicadores").session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inicio").value("2026-11-01"))
                .andExpect(jsonPath("$.fim").value("2026-11-30"))
                .andExpect(jsonPath("$.resumoEquipe.totalRegistrosValidados").value(3))
                .andExpect(jsonPath("$.resumoEquipe.presentesValidadas").value(1))
                .andExpect(jsonPath("$.resumoEquipe.ausentesValidadas").value(1))
                .andExpect(jsonPath("$.resumoEquipe.justificadasValidadas").value(1))
                .andExpect(jsonPath("$.resumoEquipe.frequenciaPercentual").value(50.00))
                .andExpect(jsonPath("$.resumoEquipe.totalMinutosValidados").value(180))
                .andExpect(jsonPath("$.porIntegrante", hasSize(2)));

        // Filtro explícito por ?mes=2026-10 -> [2026-10-01, 2026-10-31] com 100.00% e 120 min.
        mvc.perform(get("/api/pessoas/indicadores?mes=2026-10").session(login("gestor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inicio").value("2026-10-01"))
                .andExpect(jsonPath("$.fim").value("2026-10-31"))
                .andExpect(jsonPath("$.resumoEquipe.presentesValidadas").value(1))
                .andExpect(jsonPath("$.resumoEquipe.frequenciaPercentual").value(100.00))
                .andExpect(jsonPath("$.resumoEquipe.totalMinutosValidados").value(120));

        // Mês sem registros validados -> "Sem dados para calcular".
        mvc.perform(get("/api/pessoas/indicadores?mes=2026-09").session(login("gestor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumoEquipe.possuiDadosElegiveis").value(false))
                .andExpect(jsonPath("$.resumoEquipe.frequenciaPercentual").value(nullValue()))
                .andExpect(jsonPath("$.resumoEquipe.mensagemFrequencia").value("Sem dados para calcular"));

        // Mês malformado ou combinado com inicio/fim -> 422.
        mvc.perform(get("/api/pessoas/indicadores?mes=2026-13").session(login("gestor")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("MES_INVALIDO"));

        mvc.perform(get("/api/pessoas/indicadores?mes=abc").session(login("gestor")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("MES_INVALIDO"));

        mvc.perform(get("/api/pessoas/indicadores?mes=2026-11&inicio=" + LocalDate.of(2026, 11, 1))
                        .session(login("gestor")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("PERIODO_INVALIDO"));

        // Orientador: recebe porIntegrante vazio, apenas Subsistema ativo (Chassi), e zero textos de justificativa.
        String corpoOrientador = mvc.perform(get("/api/pessoas/indicadores").session(login("orientador")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.porIntegrante", empty()))
                .andExpect(jsonPath("$.porSubsistema", hasSize(1)))
                .andExpect(jsonPath("$.porSubsistema[0].subsistema.nome").value("Chassi"))
                .andExpect(jsonPath("$.porSubsistema[0].subsistema.id").value(chassi))
                .andReturn().getResponse().getContentAsString();
        assertThat(corpoOrientador).doesNotContain("Motivo médico confidencial", "Viagem particular");

        mvc.perform(get("/api/pessoas/indicadores?subsistemaId=" + subInativo).session(login("orientador")))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/pessoas/indicadores?usuarioId=" + membroChassi).session(login("orientador")))
                .andExpect(status().isForbidden());
    }
}
