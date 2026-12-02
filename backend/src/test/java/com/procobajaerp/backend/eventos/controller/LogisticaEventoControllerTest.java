package com.procobajaerp.backend.eventos.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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

class LogisticaEventoControllerTest extends TesteDeIntegracao {

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private RelogioEventos relogio;

    private long capitao;
    private long chassi;
    private long membroDelegado;
    private long membroChamada;

    @BeforeEach
    void montarCenario() {
        capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        usuario("gestor", Perfil.GESTOR, null);
        chassi = subsistemaComLider("Chassi", "liderchassi");
        membroDelegado = usuario("membrologistica", Perfil.MEMBRO, chassi);
        membroChamada = usuario("membrochamada", Perfil.MEMBRO, chassi);
        usuario("orientador", Perfil.ORIENTADOR, null);
        relogio.fixar(OffsetDateTime.parse("2026-10-15T12:00:00-03:00"));
    }

    @AfterEach
    void limparRelogio() {
        relogio.restaurar();
    }

    @Test
    void delegacaoIndependenciaDePapeisCrudEValidacoesDeAuxilioEPeriodo() throws Exception {
        MockHttpSession sessaoCapitao = login("capitao");
        MockHttpSession sessaoDelegado = login("membrologistica");
        MockHttpSession sessaoChamada = login("membrochamada");
        MockHttpSession sessaoOrientador = login("orientador");

        mvc.perform(get("/api/eventos/opcoes").session(sessaoCapitao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tiposLogistica", hasSize(5)));

        long competicaoId = criarCompeticao("Baja Nacional", sessaoCapitao);
        long eventoComumId = criarEventoComum("Treino de Campo", sessaoCapitao);

        // Primeiro designa membroChamada APENAS para chamada
        mvc.perform(json(put("/api/eventos/" + competicaoId + "/responsavel-chamada").session(sessaoCapitao),
                        jsonMapper.writeValueAsString(Map.of("usuarioIds", List.of(membroChamada)))))
                .andExpect(status().isOk());

        // Delega logística para membroDelegado preservando membroChamada na chamada!
        mvc.perform(json(put("/api/eventos/" + competicaoId + "/logistica/responsaveis").session(sessaoCapitao),
                        jsonMapper.writeValueAsString(Map.of("usuarioIds", List.of(membroDelegado)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.responsaveis", hasSize(2)));

        // Membro apenas de chamada NÃO pode criar logística (403)
        Map<String, Object> itemTransporte = payloadLogistica(
                "TRANSPORTE",
                "Fretamento van",
                "2026-11-18T21:00:00-03:00",
                "2026-11-19T06:00:00-03:00",
                true,
                "UTFPR",
                "Auxílio transporte");
        mvc.perform(json(post("/api/eventos/" + competicaoId + "/logistica").session(sessaoChamada),
                        jsonMapper.writeValueAsString(itemTransporte)))
                .andExpect(status().isForbidden());

        // Membro delegado cria, edita e consulta item de logística
        String criado = mvc.perform(json(post("/api/eventos/" + competicaoId + "/logistica").session(sessaoDelegado),
                        jsonMapper.writeValueAsString(itemTransporte)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("TRANSPORTE"))
                .andExpect(jsonPath("$.auxilioRecebido").value(true))
                .andExpect(jsonPath("$.instituicaoAuxilio").value("UTFPR"))
                .andReturn().getResponse().getContentAsString();
        long logisticaId = ((Number) JsonPath.read(criado, "$.id")).longValue();

        Map<String, Object> itemEditado = payloadLogistica(
                "HOSPEDAGEM",
                "Hotel equipe",
                "2026-11-19T12:00:00-03:00",
                "2026-11-22T12:00:00-03:00",
                false,
                null,
                null);
        mvc.perform(json(put("/api/eventos/" + competicaoId + "/logistica/" + logisticaId).session(sessaoDelegado),
                        jsonMapper.writeValueAsString(itemEditado)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("HOSPEDAGEM"))
                .andExpect(jsonPath("$.auxilioRecebido").value(false));

        // Orientador lê logística apenas de competição (200), recebe 404 em evento comum e 403 ao tentar criar
        mvc.perform(get("/api/eventos/" + competicaoId + "/logistica").session(sessaoOrientador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/eventos/" + eventoComumId + "/logistica").session(sessaoOrientador))
                .andExpect(status().isNotFound());
        mvc.perform(json(post("/api/eventos/" + competicaoId + "/logistica").session(sessaoOrientador),
                        jsonMapper.writeValueAsString(itemEditado)))
                .andExpect(status().isForbidden());

        // Validações de auxílio e período (422)
        Map<String, Object> auxilioSemInstituicao = payloadLogistica(
                "INSCRICAO", "Taxa", null, null, true, null, "Bolsa");
        mvc.perform(json(post("/api/eventos/" + competicaoId + "/logistica").session(sessaoCapitao),
                        jsonMapper.writeValueAsString(auxilioSemInstituicao)))
                .andExpect(status().isUnprocessableContent());

        Map<String, Object> instituicaoSemAuxilio = payloadLogistica(
                "ALIMENTACAO", "Refeições", null, null, false, "UTFPR", null);
        mvc.perform(json(post("/api/eventos/" + competicaoId + "/logistica").session(sessaoCapitao),
                        jsonMapper.writeValueAsString(instituicaoSemAuxilio)))
                .andExpect(status().isUnprocessableContent());

        Map<String, Object> periodoInvertido = payloadLogistica(
                "OUTRO", "Carga", "2026-11-20T12:00:00-03:00", "2026-11-19T12:00:00-03:00", false, null, null);
        mvc.perform(json(post("/api/eventos/" + competicaoId + "/logistica").session(sessaoCapitao),
                        jsonMapper.writeValueAsString(periodoInvertido)))
                .andExpect(status().isUnprocessableContent());

        // Membro delegado remove e depois perde delegação -> volta a receber 403
        mvc.perform(json(delete("/api/eventos/" + competicaoId + "/logistica/" + logisticaId).session(sessaoDelegado), ""))
                .andExpect(status().isNoContent());

        mvc.perform(json(put("/api/eventos/" + competicaoId + "/logistica/responsaveis").session(sessaoCapitao),
                        jsonMapper.writeValueAsString(Map.of("usuarioIds", List.of()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.responsaveis", hasSize(1)))
                .andExpect(jsonPath("$.responsaveis[0].usuario.id").value(membroChamada));

        mvc.perform(json(post("/api/eventos/" + competicaoId + "/logistica").session(sessaoDelegado),
                        jsonMapper.writeValueAsString(itemEditado)))
                .andExpect(status().isForbidden());

        // Evento cancelado bloqueia mutação de logística (422)
        jdbc.update("UPDATE eventos SET cancelado_em = now(), cancelado_por_usuario_id = ?, motivo_cancelamento = 'Cancelado' WHERE id = ?",
                capitao, competicaoId);
        mvc.perform(json(post("/api/eventos/" + competicaoId + "/logistica").session(sessaoCapitao),
                        jsonMapper.writeValueAsString(itemEditado)))
                .andExpect(status().isUnprocessableContent());
    }

    private static Map<String, Object> payloadLogistica(
            String tipo,
            String descricao,
            String inicioEm,
            String fimEm,
            boolean auxilioRecebido,
            String instituicaoAuxilio,
            String descricaoAuxilio) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("tipo", tipo);
        body.put("descricao", descricao);
        body.put("localReferencia", "SJC");
        body.put("inicioEm", inicioEm);
        body.put("fimEm", fimEm);
        body.put("transporteCompartilhado", true);
        body.put("equipeParceira", "Baja UEL");
        body.put("auxilioRecebido", auxilioRecebido);
        body.put("instituicaoAuxilio", instituicaoAuxilio);
        body.put("descricaoAuxilio", descricaoAuxilio);
        body.put("observacoes", "Obs");
        return body;
    }

    private long criarCompeticao(String nome, MockHttpSession sessao) throws Exception {
        Map<String, Object> body = Map.of(
                "tipo", "COMPETICAO",
                "nome", nome,
                "inicioEm", "2026-11-19T08:00:00-03:00",
                "fimEm", "2026-11-22T18:00:00-03:00",
                "competicao", Map.of("edicao", "2026"));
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
