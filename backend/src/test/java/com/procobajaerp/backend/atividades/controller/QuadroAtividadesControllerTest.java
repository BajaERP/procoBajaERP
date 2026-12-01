package com.procobajaerp.backend.atividades.controller;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;
import com.procobajaerp.backend.RelogioDeTeste;
import com.procobajaerp.backend.TesteDeIntegracao;
import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.shared.CalendarioConfig;

/** Quadro Kanban de uma Sprint com colunas, resumo, alertas, filtros e escopo por Perfil. */
class QuadroAtividadesControllerTest extends TesteDeIntegracao {

    @TestConfiguration
    static class RelogioFixo {
        @Bean
        @Primary
        RelogioDeTeste relogioDeTeste() {
            return new RelogioDeTeste(Instant.parse("2026-11-08T15:00:00Z"), CalendarioConfig.FUSO_DA_EQUIPE);
        }
    }

    @Autowired
    private RelogioDeTeste relogio;

    private long capitao;
    private long chassi;
    private long eletronica;
    private long membroChassi;
    private long membroEletronica;

    @BeforeEach
    void cenarioBase() {
        relogio.ajustar("2026-11-08T15:00:00Z"); // dia 8 da Sprint de 1 a 15: segunda metade
        capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        chassi = subsistemaComLider("Chassi", "liderchassi");
        eletronica = subsistemaComLider("Eletrônica", "lidereletronica");
        long freios = subsistemaComLider("Freios", "liderfreios");
        membroChassi = usuario("membro-chassi", Perfil.MEMBRO, chassi);
        membroEletronica = usuario("membro-eletronica", Perfil.MEMBRO, eletronica);
        usuario("membro-freios", Perfil.MEMBRO, freios);
        usuario("orientador", Perfil.ORIENTADOR, null);
    }

    @Test
    void quadroPadraoMostraASprintEmAndamentoComColunasResumoEAlertas() throws Exception {
        long sprint = inserirSprint("Sprint 1", LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 15), true);
        long planejada = inserirSprint("Sprint 2", LocalDate.of(2026, 11, 16), LocalDate.of(2026, 11, 30), false);
        long naoIniciada = criarAtividade("Não iniciada", chassi, null, List.of(membroChassi));
        long atrasada = criarAtividade("Atrasada", chassi, "2026-11-05", List.of(membroChassi));
        long pausada = criarAtividade("Pausada", chassi, null, List.of(membroChassi));
        long concluida = criarAtividade("Concluída", chassi, null, List.of(membroChassi));
        criarAtividade("Só no Backlog", chassi, null, List.of(membroChassi));
        for (long id : List.of(naoIniciada, atrasada, pausada, concluida)) {
            alocar(id, sprint);
        }
        alterarStatus(atrasada, "EM_ANDAMENTO");
        alterarStatus(pausada, "EM_ANDAMENTO");
        alterarStatus(pausada, "PAUSADA");
        alterarStatus(concluida, "EM_ANDAMENTO");
        alterarStatus(concluida, "CONCLUIDA");

        quadro("capitao", get("/api/atividades/quadro"))
                .andExpect(jsonPath("$.sprint.id").value((int) sprint))
                .andExpect(jsonPath("$.sprint.alertas.segundaMetadeAtingida").value(true))
                .andExpect(jsonPath("$.sprint.alertas.dataFinalAtingida").value(false))
                .andExpect(jsonPath("$.sprintsSelecionaveis[*].id")
                        .value(containsInAnyOrder((int) sprint, (int) planejada)))
                .andExpect(jsonPath("$.capacidades.podeGerenciarSprints").value(true))
                .andExpect(jsonPath("$.colunas.naoIniciada[*].id").value(contains((int) naoIniciada)))
                .andExpect(jsonPath("$.colunas.emAndamento[*].id").value(contains((int) atrasada)))
                .andExpect(jsonPath("$.colunas.pausada[*].id").value(contains((int) pausada)))
                .andExpect(jsonPath("$.colunas.concluida[*].id").value(contains((int) concluida)))
                .andExpect(jsonPath("$.colunas.naoIniciada[0].origemNaSprint").value("INICIAL"))
                .andExpect(jsonPath("$.colunas.naoIniciada[0].desfechoNaSprint").value("ALOCADA"))
                .andExpect(jsonPath("$.colunas.naoIniciada[0].alertas.poucoProgresso").value(true))
                .andExpect(jsonPath("$.colunas.emAndamento[0].alertas.atrasada").value(true))
                .andExpect(jsonPath("$.colunas.emAndamento[0].capacidades.transicoesDisponiveis")
                        .value(contains("PAUSADA", "CONCLUIDA")))
                .andExpect(jsonPath("$.resumo.total").value(4))
                .andExpect(jsonPath("$.resumo.naoIniciadas").value(1))
                .andExpect(jsonPath("$.resumo.emAndamento").value(1))
                .andExpect(jsonPath("$.resumo.pausadas").value(1))
                .andExpect(jsonPath("$.resumo.concluidas").value(1))
                .andExpect(jsonPath("$.resumo.poucoProgresso").value(2))
                .andExpect(jsonPath("$.resumo.atrasadas").value(1))
                .andExpect(jsonPath("$.resumo.transferidas").value(0))
                .andExpect(jsonPath("$.resumo.semResponsavelAtivo").value(0));
    }

    @Test
    void semSprintEmAndamentoOQuadroVemVazioComAsSprintsParaEscolher() throws Exception {
        long planejada = inserirSprint("Sprint 2", LocalDate.of(2026, 11, 16), LocalDate.of(2026, 11, 30), false);

        quadro("capitao", get("/api/atividades/quadro"))
                .andExpect(jsonPath("$.sprint").value(nullValue()))
                .andExpect(jsonPath("$.sprintsSelecionaveis[*].id").value(contains((int) planejada)))
                .andExpect(jsonPath("$.colunas.naoIniciada").value(empty()))
                .andExpect(jsonPath("$.colunas.emAndamento").value(empty()))
                .andExpect(jsonPath("$.colunas.pausada").value(empty()))
                .andExpect(jsonPath("$.colunas.concluida").value(empty()))
                .andExpect(jsonPath("$.resumo.total").value(0));
    }

    @Test
    void sprintEncerradaMostraODesfechoAoLadoDoEstadoAtual() throws Exception {
        long encerrada = inserirSprintEncerrada("Sprint 0", LocalDate.of(2026, 10, 15), LocalDate.of(2026, 10, 31));
        long concluida = criarAtividade("Terminou", chassi, null, List.of(membroChassi));
        long pendente = criarAtividade("Ficou pendente", chassi, null, List.of(membroChassi));
        long retirada = criarAtividade("Foi retirada", chassi, null, List.of(membroChassi));
        alterarStatus(concluida, "EM_ANDAMENTO");
        alterarStatus(concluida, "CONCLUIDA");
        inserirPassagemEncerrada(concluida, encerrada, "CONCLUIDA");
        inserirPassagemEncerrada(pendente, encerrada, "NAO_CONCLUIDA");
        inserirPassagemRetirada(retirada, encerrada);

        quadro("capitao", get("/api/atividades/quadro").param("sprintId", String.valueOf(encerrada)))
                .andExpect(jsonPath("$.sprint.situacao").value("ENCERRADA"))
                .andExpect(jsonPath("$.colunas.concluida[*].id").value(contains((int) concluida)))
                .andExpect(jsonPath("$.colunas.concluida[0].desfechoNaSprint").value("CONCLUIDA"))
                // Estado atual (Não iniciada) e resultado histórico (Não concluída / Retirada) aparecem separados.
                .andExpect(jsonPath("$.colunas.naoIniciada[*].id")
                        .value(containsInAnyOrder((int) pendente, (int) retirada)))
                .andExpect(jsonPath("$.colunas.naoIniciada[?(@.id == %d)].desfechoNaSprint".formatted(pendente))
                        .value(contains("NAO_CONCLUIDA")))
                .andExpect(jsonPath("$.colunas.naoIniciada[?(@.id == %d)].desfechoNaSprint".formatted(retirada))
                        .value(contains("RETIRADA")))
                .andExpect(jsonPath("$.resumo.total").value(3))
                .andExpect(jsonPath("$.resumo.concluidasNoEncerramento").value(1))
                .andExpect(jsonPath("$.resumo.naoConcluidasNoEncerramento").value(1))
                .andExpect(jsonPath("$.resumo.retiradas").value(1));
    }

    @Test
    void quadroRespeitaOEscopoDeLeituraDoPerfil() throws Exception {
        long sprint = inserirSprint("Sprint 1", LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 15), true);
        long planejadaVazia = inserirSprint("Sprint 2", LocalDate.of(2026, 11, 16), LocalDate.of(2026, 11, 30),
                false);
        long doChassi = criarAtividade("Do Chassi", chassi, null, List.of(membroChassi));
        long daEletronica = criarAtividade("Da Eletrônica", eletronica, null, List.of(membroEletronica));
        alocar(doChassi, sprint);
        alocar(daEletronica, sprint);

        quadro("membro-eletronica", get("/api/atividades/quadro"))
                .andExpect(jsonPath("$.sprint.id").value((int) sprint))
                .andExpect(jsonPath("$.colunas.naoIniciada[*].id").value(contains((int) daEletronica)))
                .andExpect(jsonPath("$.resumo.total").value(1))
                .andExpect(jsonPath("$.capacidades.podeGerenciarSprints").value(false));
        quadro("orientador", get("/api/atividades/quadro"))
                .andExpect(jsonPath("$.resumo.total").value(2));

        // Sem nada visível na Sprint, ela não é exposta: some do padrão e responde 404 quando pedida.
        quadro("membro-freios", get("/api/atividades/quadro"))
                .andExpect(jsonPath("$.sprint").value(nullValue()))
                .andExpect(jsonPath("$.resumo.total").value(0));
        mvc.perform(get("/api/atividades/quadro").param("sprintId", String.valueOf(sprint))
                        .session(login("membro-freios")))
                .andExpect(status().isNotFound());

        // Capitão vê inclusive uma Sprint planejada vazia.
        quadro("capitao", get("/api/atividades/quadro").param("sprintId", String.valueOf(planejadaVazia)))
                .andExpect(jsonPath("$.sprint.id").value((int) planejadaVazia))
                .andExpect(jsonPath("$.resumo.total").value(0));
        mvc.perform(get("/api/atividades/quadro").param("sprintId", "999999").session(login("capitao")))
                .andExpect(status().isNotFound());
    }

    @Test
    void filtrosDoQuadroSeCombinamComOsAlertas() throws Exception {
        long sprint = inserirSprint("Sprint 1", LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 15), true);
        long atrasada = criarAtividade("Usinar cubo", chassi, "2026-11-05", List.of(membroChassi));
        long emDia = criarAtividade("Usinar eixo", chassi, "2026-11-14", List.of(membroChassi));
        long daEletronica = criarAtividade("Soldar chicote", eletronica, "2026-11-05", List.of(membroEletronica));
        for (long id : List.of(atrasada, emDia, daEletronica)) {
            alocar(id, sprint);
            alterarStatus(id, "EM_ANDAMENTO");
        }

        quadro("capitao", get("/api/atividades/quadro").param("alerta", "ATRASADA"))
                .andExpect(jsonPath("$.colunas.emAndamento[*].id")
                        .value(containsInAnyOrder((int) atrasada, (int) daEletronica)))
                .andExpect(jsonPath("$.resumo.total").value(2));
        quadro("capitao", get("/api/atividades/quadro").param("alerta", "ATRASADA")
                        .param("subsistemaId", String.valueOf(chassi)))
                .andExpect(jsonPath("$.colunas.emAndamento[*].id").value(contains((int) atrasada)));
        quadro("membro-chassi", get("/api/atividades/quadro").param("apenasMinhas", "true").param("busca", "EIXO"))
                .andExpect(jsonPath("$.colunas.emAndamento[*].id").value(contains((int) emDia)));
    }

    @Test
    void resumoHistoricoDoQuadroContabilizaTodasAsPassagensMantendoUmCartaoPorAtividade() throws Exception {
        String sprintJson = mvc.perform(json(post("/api/sprints"), """
                {"nome":"Sprint Passagens","inicio":"2026-11-01","fim":"2026-11-15"}
                """).session(login("capitao")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long sprintId = ((Number) JsonPath.read(sprintJson, "$.id")).longValue();
        mvc.perform(json(post("/api/sprints/{id}/inicio", sprintId), "{\"confirmacao\":true}")
                        .session(login("capitao")))
                .andExpect(status().isOk());

        String atvJson = mvc.perform(json(post("/api/atividades"), """
                {"titulo":"Retirada e realocada","estimativaFibonacci":5,"prazo":"2026-11-10","subsistemaIds":[%d],"responsavelIds":[%d]}
                """.formatted(chassi, membroChassi)).session(login("capitao")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long atvId = ((Number) JsonPath.read(atvJson, "$.id")).longValue();

        mvc.perform(json(post("/api/sprints/{id}/alocacoes", sprintId), "{\"atividadeId\":" + atvId + "}")
                        .session(login("capitao")))
                .andExpect(status().isCreated());
        mvc.perform(json(post("/api/sprints/{id}/alocacoes/{atv}/retirada", sprintId, atvId), """
                {"motivo":"Pausa momentânea","destino":{"tipo":"BACKLOG"}}
                """).session(login("capitao")))
                .andExpect(status().isOk());
        mvc.perform(json(post("/api/sprints/{id}/alocacoes", sprintId), "{\"atividadeId\":" + atvId + "}")
                        .session(login("capitao")))
                .andExpect(status().isCreated());

        alterarStatus(atvId, "EM_ANDAMENTO");
        alterarStatus(atvId, "CONCLUIDA");

        mvc.perform(json(post("/api/sprints/{id}/encerramento", sprintId),
                        "{\"confirmacao\":true,\"destinosPendencias\":[]}").session(login("capitao")))
                .andExpect(status().isOk());

        quadro("capitao", get("/api/atividades/quadro").param("sprintId", String.valueOf(sprintId)))
                .andExpect(jsonPath("$.colunas.concluida[*].id").value(contains((int) atvId)))
                .andExpect(jsonPath("$.resumo.total").value(1))
                .andExpect(jsonPath("$.resumo.concluidas").value(1))
                .andExpect(jsonPath("$.resumo.retiradas").value(1))
                .andExpect(jsonPath("$.resumo.concluidasNoEncerramento").value(1))
                .andExpect(jsonPath("$.resumo.naoConcluidasNoEncerramento").value(0));
    }

    private ResultActions quadro(String apelido, MockHttpServletRequestBuilder requisicao) throws Exception {
        return mvc.perform(requisicao.session(login(apelido))).andExpect(status().isOk());
    }

    private void alterarStatus(long atividade, String novo) throws Exception {
        mvc.perform(json(put("/api/atividades/{id}/status", atividade), "{\"status\":\"%s\"}".formatted(novo))
                        .session(login("capitao")))
                .andExpect(status().isOk());
    }

    private long criarAtividade(String titulo, long subsistema, String prazo, List<Long> responsaveis)
            throws Exception {
        String campoPrazo = prazo == null ? "" : ",\"prazo\":\"%s\"".formatted(prazo);
        String resposta = mvc.perform(json(post("/api/atividades"), """
                {"titulo":"%s","subsistemaIds":[%d],"responsavelIds":%s%s}
                """.formatted(titulo, subsistema, responsaveis, campoPrazo)).session(login("capitao")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(resposta, "$.id")).longValue();
    }

    private long inserirSprint(String nome, LocalDate inicio, LocalDate fim, boolean emAndamento) {
        if (!emAndamento) {
            return jdbc.queryForObject("""
                    INSERT INTO sprints (nome, inicio, fim, criada_por_usuario_id)
                    VALUES (?, ?, ?, ?)
                    RETURNING id""", Long.class, nome, inicio, fim, capitao);
        }
        return jdbc.queryForObject("""
                INSERT INTO sprints (nome, inicio, fim, criada_por_usuario_id, iniciada_em, iniciada_por_usuario_id)
                VALUES (?, ?, ?, ?, now(), ?)
                RETURNING id""", Long.class, nome, inicio, fim, capitao, capitao);
    }

    private long inserirSprintEncerrada(String nome, LocalDate inicio, LocalDate fim) {
        return jdbc.queryForObject("""
                INSERT INTO sprints (nome, inicio, fim, criada_por_usuario_id, iniciada_em, iniciada_por_usuario_id,
                    encerrada_em, encerrada_por_usuario_id)
                VALUES (?, ?, ?, ?, now() - interval '10 days', ?, now() - interval '1 day', ?)
                RETURNING id""", Long.class, nome, inicio, fim, capitao, capitao, capitao);
    }

    private void alocar(long atividade, long sprint) {
        jdbc.update("""
                INSERT INTO atividades_sprints (atividade_id, sprint_id, origem)
                VALUES (?, ?, 'INICIAL'::tipo_entrada_sprint)""", atividade, sprint);
    }

    private void inserirPassagemEncerrada(long atividade, long sprint, String estadoNoEncerramento) {
        jdbc.update("""
                INSERT INTO atividades_sprints (atividade_id, sprint_id, origem, entrada_em, saida_em,
                    estado_no_encerramento, encerrada_por_usuario_id)
                VALUES (?, ?, 'INICIAL'::tipo_entrada_sprint, now() - interval '10 days', now() - interval '1 day',
                    ?::estado_atividade, ?)""", atividade, sprint, estadoNoEncerramento, capitao);
    }

    private void inserirPassagemRetirada(long atividade, long sprint) {
        jdbc.update("""
                INSERT INTO atividades_sprints (atividade_id, sprint_id, origem, entrada_em, saida_em,
                    retirada_antes_encerramento, encerrada_por_usuario_id, motivo_transferencia)
                VALUES (?, ?, 'INICIAL'::tipo_entrada_sprint, now() - interval '10 days', now() - interval '5 days',
                    true, ?, 'Mudou a prioridade')""", atividade, sprint, capitao);
    }
}
