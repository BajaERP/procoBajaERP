package com.procobajaerp.backend.eventos.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;

import com.jayway.jsonpath.JsonPath;
import com.procobajaerp.backend.TesteDeIntegracao;
import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.eventos.service.RelogioEventos;

import tools.jackson.databind.json.JsonMapper;

class InscricaoCompeticaoControllerTest extends TesteDeIntegracao {

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private RelogioEventos relogio;

    private long capitao;
    private long chassi;
    private long liderChassi;
    private long membroChassi;

    @BeforeEach
    void montarCenario() {
        capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        usuario("gestor", Perfil.GESTOR, null);
        chassi = subsistemaComLider("Chassi", "liderchassi");
        liderChassi = jdbc.queryForObject("SELECT lider_usuario_id FROM subsistemas WHERE id = ?", Long.class, chassi);
        membroChassi = usuario("membrochassi", Perfil.MEMBRO, chassi);
        usuario("orientador", Perfil.ORIENTADOR, null);
        relogio.fixar(OffsetDateTime.parse("2026-10-15T12:00:00-03:00"));
    }

    @AfterEach
    void limparRelogio() {
        relogio.restaurar();
    }

    @Test
    void cicloDeAutoInscricaoAdministracaoJanelaEReabertura() throws Exception {
        MockHttpSession sessaoCapitao = login("capitao");
        MockHttpSession sessaoLider = login("liderchassi");
        MockHttpSession sessaoMembro = login("membrochassi");
        MockHttpSession sessaoOrientador = login("orientador");

        long competicaoId = criarCompeticao("Baja Nacional", "2026-10-01", "2026-11-05", sessaoCapitao);
        long eventoComumId = criarEventoComum("Teste de Pista", sessaoCapitao);

        // Evento comum retorna 422
        mvc.perform(get("/api/eventos/" + eventoComumId + "/inscricoes").session(sessaoMembro))
                .andExpect(status().isUnprocessableContent());

        // Membro realiza auto-inscrição dentro da janela
        String respMembro = mvc.perform(json(post("/api/eventos/" + competicaoId + "/inscricoes").session(sessaoMembro),
                        jsonMapper.writeValueAsString(Map.of("observacoes", "CNH válida"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDENTE"))
                .andExpect(jsonPath("$.usuario.id").value(membroChassi))
                .andReturn().getResponse().getContentAsString();
        long inscricaoMembroId = ((Number) JsonPath.read(respMembro, "$.id")).longValue();

        // Duplicada ativa retorna 409
        mvc.perform(json(post("/api/eventos/" + competicaoId + "/inscricoes").session(sessaoMembro), "{}"))
                .andExpect(status().isConflict());

        // Membro NÃO pode confirmar a própria inscrição (403) nem inscrever terceiros (403)
        mvc.perform(json(put("/api/eventos/" + competicaoId + "/inscricoes/" + inscricaoMembroId).session(sessaoMembro),
                        jsonMapper.writeValueAsString(Map.of("status", "CONFIRMADA"))))
                .andExpect(status().isForbidden());
        mvc.perform(json(post("/api/eventos/" + competicaoId + "/inscricoes").session(sessaoLider),
                        jsonMapper.writeValueAsString(Map.of("usuarioId", capitao))))
                .andExpect(status().isForbidden());

        // Capitão confirma inscrição do membro e inscreve o Líder já confirmado
        mvc.perform(json(put("/api/eventos/" + competicaoId + "/inscricoes/" + inscricaoMembroId).session(sessaoCapitao),
                        jsonMapper.writeValueAsString(Map.of("status", "CONFIRMADA", "observacoes", "Piloto titular"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMADA"));

        mvc.perform(json(post("/api/eventos/" + competicaoId + "/inscricoes").session(sessaoCapitao),
                        jsonMapper.writeValueAsString(Map.of("usuarioId", liderChassi, "status", "CONFIRMADA"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMADA"));

        // Contadores no detalhe do evento e leitura liberada para Orientador
        mvc.perform(get("/api/eventos/" + competicaoId).session(sessaoOrientador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.competicao.totalInscricoesAtivas").value(2))
                .andExpect(jsonPath("$.competicao.totalInscricoesConfirmadas").value(2));

        mvc.perform(get("/api/eventos/" + competicaoId + "/inscricoes").session(sessaoOrientador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        // Orientador não pode se inscrever (403)
        mvc.perform(json(post("/api/eventos/" + competicaoId + "/inscricoes").session(sessaoOrientador), "{}"))
                .andExpect(status().isForbidden());

        // Membro cancela a própria inscrição e depois se reinscreve (reabertura sem violar unique)
        mvc.perform(json(delete("/api/eventos/" + competicaoId + "/inscricoes/minha").session(sessaoMembro), ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELADA"));

        mvc.perform(json(post("/api/eventos/" + competicaoId + "/inscricoes").session(sessaoMembro),
                        jsonMapper.writeValueAsString(Map.of("observacoes", "Reinscrito"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(inscricaoMembroId))
                .andExpect(jsonPath("$.status").value("PENDENTE"));

        // Fora da janela: auto-inscrição de membro/líder retorna 422
        relogio.fixar(OffsetDateTime.parse("2026-11-10T10:00:00-03:00"));
        usuario("novomembro", Perfil.MEMBRO, chassi);
        MockHttpSession sessaoNovo = login("novomembro");
        mvc.perform(json(post("/api/eventos/" + competicaoId + "/inscricoes").session(sessaoNovo), "{}"))
                .andExpect(status().isUnprocessableContent());

        // Competição cancelada bloqueia cancelamento/inscrição (422)
        jdbc.update("UPDATE eventos SET cancelado_em = now(), cancelado_por_usuario_id = ?, motivo_cancelamento = 'Cancelada' WHERE id = ?",
                capitao, competicaoId);
        mvc.perform(json(delete("/api/eventos/" + competicaoId + "/inscricoes/minha").session(sessaoMembro), ""))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void requisicoesSimultaneasParaMesmoUsuarioProduzemUmCreatedEUmConflito() throws Exception {
        MockHttpSession sessaoCapitao = login("capitao");
        MockHttpSession sessaoMembro1 = login("membrochassi");
        MockHttpSession sessaoMembro2 = login("membrochassi");

        long competicaoId = criarCompeticao("Baja Concorrente", "2026-10-01", "2026-11-05", sessaoCapitao);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch partida = new CountDownLatch(1);
        try {
            Future<Integer> r1 = pool.submit(() -> chamarInscricao(competicaoId, sessaoMembro1, partida));
            Future<Integer> r2 = pool.submit(() -> chamarInscricao(competicaoId, sessaoMembro2, partida));
            partida.countDown();
            List<Integer> codigos = new ArrayList<>();
            codigos.add(r1.get());
            codigos.add(r2.get());
            assertThat(codigos).containsExactlyInAnyOrder(201, 409);
        } finally {
            pool.shutdownNow();
        }

        Integer totalNoBanco = jdbc.queryForObject(
                "SELECT COUNT(*) FROM inscricoes_competicao WHERE competicao_evento_id = ? AND usuario_id = ?",
                Integer.class, competicaoId, membroChassi);
        assertThat(totalNoBanco).isEqualTo(1);
    }

    private int chamarInscricao(long competicaoId, MockHttpSession sessao, CountDownLatch partida) throws Exception {
        partida.await();
        return mvc.perform(json(post("/api/eventos/" + competicaoId + "/inscricoes").session(sessao), "{}"))
                .andReturn().getResponse().getStatus();
    }

    private long criarCompeticao(String nome, String inicioInsc, String fimInsc, MockHttpSession sessao) throws Exception {
        Map<String, Object> body = Map.of(
                "tipo", "COMPETICAO",
                "nome", nome,
                "inicioEm", "2026-11-19T08:00:00-03:00",
                "fimEm", "2026-11-22T18:00:00-03:00",
                "competicao", Map.of(
                        "edicao", "2026",
                        "inscricaoInicio", inicioInsc,
                        "inscricaoFim", fimInsc));
        String resp = mvc.perform(json(post("/api/eventos").session(sessao), jsonMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(resp, "$.id")).longValue();
    }

    private long criarEventoComum(String nome, MockHttpSession sessao) throws Exception {
        Map<String, Object> body = Map.of(
                "tipo", "EVENTO",
                "nome", nome,
                "inicioEm", "2026-10-23T09:00:00-03:00",
                "fimEm", "2026-10-23T12:00:00-03:00");
        String resp = mvc.perform(json(post("/api/eventos").session(sessao), jsonMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(resp, "$.id")).longValue();
    }
}
