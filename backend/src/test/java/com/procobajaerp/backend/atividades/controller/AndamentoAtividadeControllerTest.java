package com.procobajaerp.backend.atividades.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.procobajaerp.backend.TesteDeIntegracao;
import com.procobajaerp.backend.equipe.domain.Perfil;

/** Atualização de andamento e reabertura de Atividades pela API autenticada (#95). */
class AndamentoAtividadeControllerTest extends TesteDeIntegracao {

    private long capitao;
    private long chassi;
    private long freios;
    private long eletronica;
    private long membroChassi;
    private long membroEletronica;

    @BeforeEach
    void cenarioBase() {
        capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        chassi = subsistemaComLider("Chassi", "liderchassi");
        freios = subsistemaComLider("Freios", "liderfreios");
        eletronica = subsistemaComLider("Eletrônica", "lidereletronica");
        usuario("gestor", Perfil.GESTOR, chassi);
        membroChassi = usuario("membro-chassi", Perfil.MEMBRO, chassi);
        membroEletronica = usuario("membro-eletronica", Perfil.MEMBRO, eletronica);
        usuario("orientador", Perfil.ORIENTADOR, null);
    }

    @Test
    void membroResponsavelIniciaPausaRetomaEConcluiComAutorEDataNoHistorico() throws Exception {
        long id = criarAtividade("Soldar suporte do banco", List.of(chassi), List.of(membroChassi));

        alterarStatus("membro-chassi", id, "EM_ANDAMENTO", "Começando hoje")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EM_ANDAMENTO"))
                .andExpect(jsonPath("$.concluidaEm").value(nullValue()))
                .andExpect(jsonPath("$.capacidades.transicoesDisponiveis").value(contains("PAUSADA", "CONCLUIDA")));
        alterarStatus("membro-chassi", id, "PAUSADA", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAUSADA"));
        alterarStatus("membro-chassi", id, "EM_ANDAMENTO", null)
                .andExpect(status().isOk());
        alterarStatus("membro-chassi", id, "CONCLUIDA", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONCLUIDA"))
                .andExpect(jsonPath("$.concluidaEm").value(notNullValue()))
                .andExpect(jsonPath("$.capacidades.transicoesDisponiveis").value(empty()))
                // Membro não reabre: a capacidade já vem desligada para ele.
                .andExpect(jsonPath("$.capacidades.podeReabrir").value(false));

        assertThat(jdbc.queryForObject("SELECT status::text FROM atividades WHERE id = ?", String.class, id))
                .isEqualTo("CONCLUIDA");
        List<Map<String, Object>> historico = jdbc.queryForList("""
                SELECT status_anterior::text AS anterior, status_novo::text AS novo,
                       alterado_por_usuario_id AS autor, alterado_em, observacao
                FROM historico_status_atividades WHERE atividade_id = ? ORDER BY id""", id);
        // O primeiro evento é o da criação (NULL → NAO_INICIADA), gravado pela #69.
        assertThat(historico).extracting(h -> h.get("anterior") + "→" + h.get("novo")).containsExactly(
                "null→NAO_INICIADA",
                "NAO_INICIADA→EM_ANDAMENTO",
                "EM_ANDAMENTO→PAUSADA",
                "PAUSADA→EM_ANDAMENTO",
                "EM_ANDAMENTO→CONCLUIDA");
        assertThat(historico.subList(1, historico.size()))
                .allSatisfy(h -> {
                    assertThat(((Number) h.get("autor")).longValue()).isEqualTo(membroChassi);
                    assertThat(h.get("alterado_em")).isNotNull();
                });
        assertThat(historico.get(1).get("observacao")).isEqualTo("Começando hoje");

        mvc.perform(get("/api/atividades/{id}/historico", id).session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.andamento[0].statusNovo").value("CONCLUIDA"))
                .andExpect(jsonPath("$.andamento[0].alteradoPor.id").value(membroChassi));
    }

    @Test
    void liderAtualizaAtividadeCompartilhadaEmQueSeuSubsistemaParticipa() throws Exception {
        long id = criarAtividade("Integrar freio ao chassi", List.of(chassi, freios), List.of(membroChassi));

        alterarStatus("liderfreios", id, "EM_ANDAMENTO", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EM_ANDAMENTO"));
        // O Líder de um Subsistema que não participa consegue ler, mas não comandar.
        alterarStatus("lidereletronica", id, "PAUSADA", null)
                .andExpect(status().isForbidden());
    }

    @Test
    void recusaQuemNaoTemPermissaoSemAlterarEstadoNemHistorico() throws Exception {
        long id = criarAtividade("Revisar chicote", List.of(eletronica), List.of());
        long eventosAntes = eventos(id);

        // Membro do próprio Subsistema vê a Atividade, mas não é Responsável: 403.
        alterarStatus("membro-eletronica", id, "EM_ANDAMENTO", null)
                .andExpect(status().isForbidden());
        // Orientador vê Atividades de Subsistemas ativos, mas nunca altera andamento.
        alterarStatus("orientador", id, "EM_ANDAMENTO", null)
                .andExpect(status().isForbidden());
        // Membro de outro Subsistema, sem ser Responsável, nem enxerga a Atividade: 404.
        alterarStatus("membro-chassi", id, "EM_ANDAMENTO", null)
                .andExpect(status().isNotFound());

        assertThat(jdbc.queryForObject("SELECT status::text FROM atividades WHERE id = ?", String.class, id))
                .isEqualTo("NAO_INICIADA");
        assertThat(eventos(id)).isEqualTo(eventosAntes);
    }

    @Test
    void recusaTransicoesForaDoGrafoNaoConcluidaEAtividadeArquivada() throws Exception {
        long id = criarAtividade("Trocar rolamento", List.of(chassi), List.of(membroChassi));

        alterarStatus("capitao", id, "CONCLUIDA", null).andExpect(status().isConflict());
        alterarStatus("capitao", id, "NAO_INICIADA", null).andExpect(status().isConflict());
        alterarStatus("capitao", id, "NAO_CONCLUIDA", null).andExpect(status().isUnprocessableContent());
        mvc.perform(json(put("/api/atividades/{id}/status", id), "{}").session(login("capitao")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.status").exists());

        mvc.perform(json(post("/api/atividades/{id}/arquivamento", id), Map.of("motivo", "Duplicada"))
                        .session(login("capitao")))
                .andExpect(status().isOk());
        alterarStatus("capitao", id, "EM_ANDAMENTO", null).andExpect(status().isConflict());
        assertThat(eventos(id)).isEqualTo(1);
    }

    @Test
    void emAtividadeArquivadaQuemNaoTemPermissaoRecebe403EQuemTemRecebe409() throws Exception {
        long id = criarAtividade("Peça descontinuada", List.of(chassi), List.of(membroChassi));
        alterarStatus("capitao", id, "EM_ANDAMENTO", null).andExpect(status().isOk());
        alterarStatus("capitao", id, "CONCLUIDA", null).andExpect(status().isOk());
        mvc.perform(json(post("/api/atividades/{id}/arquivamento", id), Map.of("motivo", "Projeto mudou"))
                        .session(login("capitao")))
                .andExpect(status().isOk());
        long eventosAntes = eventos(id);

        // Sem permissão: 403, antes de revelar qualquer conflito de estado.
        alterarStatus("orientador", id, "EM_ANDAMENTO", null).andExpect(status().isForbidden());
        alterarStatus("membro-eletronica", id, "EM_ANDAMENTO", null).andExpect(status().isNotFound());
        reabrir("orientador", id, "Voltou ao projeto").andExpect(status().isForbidden());
        reabrir("membro-chassi", id, "Voltou ao projeto").andExpect(status().isForbidden());
        // Com permissão: o bloqueio é o arquivamento, 409.
        alterarStatus("capitao", id, "EM_ANDAMENTO", null).andExpect(status().isConflict());
        alterarStatus("membro-chassi", id, "EM_ANDAMENTO", null).andExpect(status().isConflict());
        reabrir("capitao", id, "Voltou ao projeto").andExpect(status().isConflict());
        reabrir("liderchassi", id, "Voltou ao projeto").andExpect(status().isConflict());

        assertThat(eventos(id)).isEqualTo(eventosAntes);
    }

    @Test
    void liderReabreAtividadeExclusivaSemApagarDesfechoDeSprintEncerrada() throws Exception {
        long id = criarAtividade("Fabricar gaiola", List.of(chassi), List.of(membroChassi));
        alterarStatus("membro-chassi", id, "EM_ANDAMENTO", null).andExpect(status().isOk());
        alterarStatus("membro-chassi", id, "CONCLUIDA", null).andExpect(status().isOk());
        long sprintEncerrada = inserirSprintEncerrada("Sprint 1", LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 15));
        long alocacao = inserirAlocacaoEncerrada(id, sprintEncerrada, "CONCLUIDA");

        mvc.perform(json(post("/api/atividades/{id}/reabertura", id), Map.of("motivo", "Solda trincou no teste"))
                        .session(login("liderchassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EM_ANDAMENTO"))
                .andExpect(jsonPath("$.concluidaEm").value(nullValue()));

        Map<String, Object> ultimo = jdbc.queryForMap("""
                SELECT status_anterior::text AS anterior, status_novo::text AS novo, observacao
                FROM historico_status_atividades WHERE atividade_id = ? ORDER BY id DESC LIMIT 1""", id);
        assertThat(ultimo).containsEntry("anterior", "CONCLUIDA")
                .containsEntry("novo", "EM_ANDAMENTO")
                .containsEntry("observacao", "Solda trincou no teste");
        assertThat(jdbc.queryForObject(
                "SELECT estado_no_encerramento::text FROM atividades_sprints WHERE id = ?", String.class, alocacao))
                .isEqualTo("CONCLUIDA");
        mvc.perform(get("/api/atividades/{id}/historico", id).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alocacoes[0].estadoNoEncerramento").value("CONCLUIDA"))
                .andExpect(jsonPath("$.andamento[0].statusAnterior").value("CONCLUIDA"));

        // Depois de reaberta, o trabalho segue o grafo normal.
        alterarStatus("membro-chassi", id, "CONCLUIDA", null).andExpect(status().isOk());
    }

    @Test
    void reaberturaExigeMotivoAtividadeConcluidaEPerfilAutorizado() throws Exception {
        long compartilhada = criarAtividade("Projeto do suporte", List.of(chassi, freios), List.of(membroChassi));
        alterarStatus("capitao", compartilhada, "EM_ANDAMENTO", null).andExpect(status().isOk());
        alterarStatus("capitao", compartilhada, "CONCLUIDA", null).andExpect(status().isOk());

        // Compartilhada: só Capitão ou Gestor reabre.
        reabrir("liderchassi", compartilhada, "Faltou cota").andExpect(status().isForbidden());
        reabrir("membro-chassi", compartilhada, "Faltou cota").andExpect(status().isForbidden());
        reabrir("orientador", compartilhada, "Faltou cota").andExpect(status().isForbidden());
        mvc.perform(json(post("/api/atividades/{id}/reabertura", compartilhada), Map.of("motivo", "   "))
                        .session(login("gestor")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.motivo").exists());
        reabrir("gestor", compartilhada, "Faltou cota").andExpect(status().isOk());
        // Já não está concluída.
        reabrir("gestor", compartilhada, "De novo").andExpect(status().isConflict());

        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM historico_status_atividades WHERE atividade_id = ? AND status_anterior = 'CONCLUIDA'",
                Long.class, compartilhada)).isEqualTo(1L);
    }

    @Test
    void liderResponsavelEmAtividadeDeOutroSubsistemaNaoPodeAlterarAndamento() throws Exception {
        long liderEletronica = jdbc.queryForObject("SELECT id FROM usuarios WHERE ra = ?", Long.class, ra("lidereletronica"));
        long id = criarAtividade("Revisar gabarito do chassi", List.of(chassi), List.of(liderEletronica));
        long eventosAntes = eventos(id);

        mvc.perform(get("/api/atividades/{id}", id).session(login("lidereletronica")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.capacidades.podeAlterarAndamento").value(false))
                .andExpect(jsonPath("$.capacidades.transicoesDisponiveis").value(empty()))
                .andExpect(jsonPath("$.capacidades.podeReabrir").value(false));

        alterarStatus("lidereletronica", id, "EM_ANDAMENTO", null)
                .andExpect(status().isForbidden());

        assertThat(jdbc.queryForObject("SELECT status::text FROM atividades WHERE id = ?", String.class, id))
                .isEqualTo("NAO_INICIADA");
        assertThat(eventos(id)).isEqualTo(eventosAntes);
    }

    private ResultActions alterarStatus(String apelido, long id, String status, String observacao) throws Exception {
        String corpo = observacao == null
                ? "{\"status\":\"%s\"}".formatted(status)
                : "{\"status\":\"%s\",\"observacao\":\"%s\"}".formatted(status, observacao);
        return mvc.perform(json(put("/api/atividades/{id}/status", id), corpo).session(login(apelido)));
    }

    private ResultActions reabrir(String apelido, long id, String motivo) throws Exception {
        return mvc.perform(json(post("/api/atividades/{id}/reabertura", id), Map.of("motivo", motivo))
                .session(login(apelido)));
    }

    private long criarAtividade(String titulo, List<Long> subsistemas, List<Long> responsaveis) throws Exception {
        String resposta = mvc.perform(json(post("/api/atividades"), """
                {"titulo":"%s","subsistemaIds":%s,"responsavelIds":%s}
                """.formatted(titulo, subsistemas, responsaveis)).session(login("capitao")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(resposta, "$.id")).longValue();
    }

    private long eventos(long atividadeId) {
        return jdbc.queryForObject("SELECT count(*) FROM historico_status_atividades WHERE atividade_id = ?",
                Long.class, atividadeId);
    }

    private long inserirSprintEncerrada(String nome, LocalDate inicio, LocalDate fim) {
        return jdbc.queryForObject("""
                INSERT INTO sprints (nome, inicio, fim, criada_por_usuario_id, iniciada_em, iniciada_por_usuario_id,
                    encerrada_em, encerrada_por_usuario_id)
                VALUES (?, ?, ?, ?, now() - interval '10 days', ?, now() - interval '1 day', ?)
                RETURNING id""", Long.class, nome, inicio, fim, capitao, capitao, capitao);
    }

    private long inserirAlocacaoEncerrada(long atividadeId, long sprintId, String estadoNoEncerramento) {
        return jdbc.queryForObject("""
                INSERT INTO atividades_sprints (atividade_id, sprint_id, origem, entrada_em, saida_em,
                    estado_no_encerramento, encerrada_por_usuario_id)
                VALUES (?, ?, 'INICIAL'::tipo_entrada_sprint, now() - interval '10 days', now() - interval '1 day',
                    ?::estado_atividade, ?)
                RETURNING id""", Long.class, atividadeId, sprintId, estadoNoEncerramento, capitao);
    }
}
