package com.procobajaerp.backend.pessoas.controller;

import java.time.OffsetDateTime;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.procobajaerp.backend.TesteDeIntegracao;
import com.procobajaerp.backend.equipe.domain.Perfil;

class ParticipacaoEventoControllerTest extends TesteDeIntegracao {

    private long capitao;
    private long gestor;
    private long chassi;
    private long eletronica;
    private long liderChassi;
    private long liderEletronica;
    private long membroChassi;
    private long membroEletronica;

    @BeforeEach
    void cenarioBase() {
        capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        gestor = usuario("gestor", Perfil.GESTOR, null);
        gestorFinanceiro(gestor, capitao);

        chassi = subsistema("Chassi");
        liderChassi = usuario("liderchassi", Perfil.LIDER, chassi);
        jdbc.update("UPDATE subsistemas SET lider_usuario_id = ?, ativo = true WHERE id = ?", liderChassi, chassi);

        eletronica = subsistema("Eletrônica");
        liderEletronica = usuario("lidereletronica", Perfil.LIDER, eletronica);
        jdbc.update("UPDATE subsistemas SET lider_usuario_id = ?, ativo = true WHERE id = ?",
                liderEletronica, eletronica);

        membroChassi = usuario("membro-chassi", Perfil.MEMBRO, chassi);
        membroEletronica = usuario("membro-eletronica", Perfil.MEMBRO, eletronica);
        usuario("orientador", Perfil.ORIENTADOR, null);
    }

    @Test
    void controlaReuniaoConjuntaGestoresLogisticaTrocaDeResponsavelPrevistaECancelamentoNosIndicadores()
            throws Exception {
        OffsetDateTime passado = OffsetDateTime.now().minusHours(2);
        OffsetDateTime futuro = OffsetDateTime.now().plusHours(4);

        // Orientador bloqueado (403).
        long reuniaoConjuntaId = criarEvento("REUNIAO", "Reunião Semanal Conjunta", passado, capitao);
        jdbc.update("INSERT INTO reunioes (evento_id, tipo_evento, semanal, dos_gestores) VALUES (?, 'REUNIAO'::tipo_evento, true, false)",
                reuniaoConjuntaId);
        jdbc.update("INSERT INTO reunioes_subsistemas (reuniao_evento_id, subsistema_id) VALUES (?, ?), (?, ?)",
                reuniaoConjuntaId, chassi, reuniaoConjuntaId, eletronica);

        mvc.perform(get("/api/pessoas/eventos/{id}/participacoes", reuniaoConjuntaId).session(login("orientador")))
                .andExpect(status().isForbidden());

        // 1) Reunião semanal conjunta: sugestão e chamada do Líder ficam estritamente restritas ao próprio Subsistema!
        mvc.perform(get("/api/pessoas/eventos/{id}/participacoes", reuniaoConjuntaId).session(login("liderchassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.capacidades.podeGerenciarPrevistas").value(true))
                .andExpect(jsonPath("$.capacidades.podeLancarChamadaFinal").value(true))
                .andExpect(jsonPath("$.sugestoesUsuarioIds", hasSize(2)));

        mvc.perform(json(post("/api/pessoas/eventos/{id}/participacoes/chamada", reuniaoConjuntaId), """
                {"itens":[
                  {"usuarioId":%d,"situacao":"PRESENTE"},
                  {"usuarioId":%d,"situacao":"PRESENTE"}
                ]}
                """.formatted(membroChassi, membroEletronica)).session(login("liderchassi")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("LOTE_CHAMADA_EVENTO_INVALIDO"))
                .andExpect(jsonPath("$.itensInvalidos[0].codigo").value("FORA_DO_ESCOPO"));

        // 2) Reunião dos Gestores: apenas o Gestor responsável opera prevista/chamada.
        long reuniaoGestoresId = criarEvento("REUNIAO", "Reunião dos Gestores", passado, gestor);
        jdbc.update("INSERT INTO reunioes (evento_id, tipo_evento, semanal, dos_gestores) VALUES (?, 'REUNIAO'::tipo_evento, false, true)",
                reuniaoGestoresId);

        mvc.perform(json(post("/api/pessoas/eventos/{id}/participacoes/chamada", reuniaoGestoresId), """
                {"itens":[{"usuarioId":%d,"situacao":"PRESENTE"}]}
                """.formatted(gestor)).session(login("capitao")))
                .andExpect(status().isForbidden());

        mvc.perform(json(put("/api/pessoas/eventos/{id}/participacoes/previstas", reuniaoGestoresId), """
                {"usarSugestao":true}
                """).session(login("gestor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].situacao").value("PREVISTA"));

        // 3) Competição com inscrição CONFIRMADA e responsável de Logística independente da chamada.
        long competicaoId = criarEvento("COMPETICAO", "Baja Nacional", passado, null);
        jdbc.update("INSERT INTO competicoes (evento_id, tipo_evento, edicao) VALUES (?, 'COMPETICAO'::tipo_evento, '2026')",
                competicaoId);
        jdbc.update("INSERT INTO inscricoes_competicao (competicao_evento_id, usuario_id, status) VALUES (?, ?, 'CONFIRMADA'), (?, ?, 'PENDENTE')",
                competicaoId, membroChassi, competicaoId, membroEletronica);
        jdbc.update("INSERT INTO evento_responsaveis (evento_id, usuario_id, registra_participacao, gerencia_logistica) VALUES (?, ?, false, true), (?, ?, true, false)",
                competicaoId, liderEletronica, competicaoId, liderChassi);

        mvc.perform(get("/api/pessoas/eventos/{id}/participacoes", competicaoId).session(login("liderchassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sugestoesUsuarioIds", contains((int) membroChassi)));

        // Atribuição apenas de Logística (liderEletronica) não autoriza chamada (403).
        mvc.perform(json(post("/api/pessoas/eventos/{id}/participacoes/chamada", competicaoId), """
                {"itens":[{"usuarioId":%d,"situacao":"PRESENTE"}]}
                """.formatted(membroChassi)).session(login("lidereletronica")))
                .andExpect(status().isForbidden());

        // 4) Evento geral: sem responsável (422), antes do início (422), chamada e troca de responsável.
        long eventoSemRespId = criarEvento("EVENTO", "Workshop Solda", passado, null);
        mvc.perform(json(post("/api/pessoas/eventos/{id}/participacoes/chamada", eventoSemRespId), """
                {"itens":[{"usuarioId":%d,"situacao":"PRESENTE"}]}
                """.formatted(membroChassi)).session(login("capitao")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("SEM_RESPONSAVEL_CHAMADA"));

        long eventoFuturoId = criarEvento("EVENTO", "Visita Técnica", futuro, null);
        jdbc.update("INSERT INTO evento_responsaveis (evento_id, usuario_id, registra_participacao, gerencia_logistica) VALUES (?, ?, true, false)",
                eventoFuturoId, liderChassi);
        mvc.perform(json(post("/api/pessoas/eventos/{id}/participacoes/chamada", eventoFuturoId), """
                {"itens":[{"usuarioId":%d,"situacao":"PRESENTE"}]}
                """.formatted(membroChassi)).session(login("liderchassi")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("EVENTO_NAO_INICIADO"));

        // Evento real passado com troca de responsável preservando autoria anterior.
        long eventoGeralId = criarEvento("EVENTO", "Mutirão de Usinagem", passado, null);
        jdbc.update("INSERT INTO evento_responsaveis (evento_id, usuario_id, registra_participacao, gerencia_logistica) VALUES (?, ?, true, false)",
                eventoGeralId, liderChassi);

        mvc.perform(json(put("/api/pessoas/eventos/{id}/participacoes/previstas", eventoGeralId), """
                {"usuarioIds":[%d,%d]}
                """.formatted(membroChassi, membroEletronica)).session(login("liderchassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        // PREVISTA fica fora da fila de validação (422).
        String previstasJson = mvc.perform(get("/api/pessoas/eventos/{id}/participacoes", eventoGeralId).session(login("capitao")))
                .andReturn().getResponse().getContentAsString();
        long prevChassiId = ((Number) JsonPath.read(previstasJson, "$.participacoes[0].id")).longValue();

        mvc.perform(json(post("/api/pessoas/eventos/{id}/participacoes/validacao", eventoGeralId), """
                {"ids":[%d]}
                """.formatted(prevChassiId)).session(login("capitao")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("LOTE_VALIDACAO_INVALIDO"));

        // Líder Chassi confirma parte da chamada (membroChassi PRESENTE, gestor PRESENTE).
        String chamada1 = mvc.perform(json(post("/api/pessoas/eventos/{id}/participacoes/chamada", eventoGeralId), """
                {"itens":[
                  {"usuarioId":%d,"situacao":"PRESENTE"},
                  {"usuarioId":%d,"situacao":"PRESENTE"}
                ]}
                """.formatted(membroChassi, gestor)).session(login("liderchassi")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long pMembroChassiId = ((Number) JsonPath.read(chamada1, "$[0].id")).longValue();
        long pGestorId = ((Number) JsonPath.read(chamada1, "$[1].id")).longValue();

        // Troca de responsável para liderEletronica: liderChassi perde acesso e nova responsável completa pendência!
        jdbc.update("DELETE FROM evento_responsaveis WHERE evento_id = ?", eventoGeralId);
        jdbc.update("INSERT INTO evento_responsaveis (evento_id, usuario_id, registra_participacao, gerencia_logistica) VALUES (?, ?, true, false)",
                eventoGeralId, liderEletronica);

        mvc.perform(json(post("/api/pessoas/eventos/{id}/participacoes/chamada", eventoGeralId), """
                {"itens":[{"usuarioId":%d,"situacao":"AUSENTE"}]}
                """.formatted(membroEletronica)).session(login("liderchassi")))
                .andExpect(status().isForbidden());

        String chamada2 = mvc.perform(json(post("/api/pessoas/eventos/{id}/participacoes/chamada", eventoGeralId), """
                {"itens":[{"usuarioId":%d,"situacao":"AUSENTE"}]}
                """.formatted(membroEletronica)).session(login("lidereletronica")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long pMembroEletrId = ((Number) JsonPath.read(chamada2, "$[0].id")).longValue();

        // Autoria anterior preservada em pMembroChassiId; Membro vê apenas a própria participação!
        mvc.perform(get("/api/pessoas/eventos/{id}/participacoes", eventoGeralId).session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.participacoes", hasSize(1)))
                .andExpect(jsonPath("$.participacoes[0].registradaPor.nome").value("liderchassi"));

        // Gestor valida todas as finais (inclusive própria), deixando eventual PREVISTA restante fora dos indicadores!
        mvc.perform(json(post("/api/pessoas/eventos/{id}/participacoes/validacao", eventoGeralId), """
                {"ids":[%d,%d,%d],"observacao":"Chamada conferida"}
                """.formatted(pMembroChassiId, pGestorId, pMembroEletrId)).session(login("gestor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].validada").value(true));

        // Corrigir validada por Capitão devolve à fila e revalidação coloca nos indicadores (2 PRESENTES, 1 JUSTIFICADA = 100%).
        mvc.perform(json(post("/api/pessoas/eventos/{id}/participacoes/{pid}/correcao", eventoGeralId, pMembroEletrId), """
                {"situacao":"JUSTIFICADA","justificativa":"Atestado médico enviado","motivo":"Documentação conferida"}
                """).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.validada").value(false));

        mvc.perform(json(post("/api/pessoas/eventos/{id}/participacoes/validacao", eventoGeralId), """
                {"ids":[%d]}
                """.formatted(pMembroEletrId)).session(login("capitao")))
                .andExpect(status().isOk());

        // Evento cancelado: bloqueia operações (409) e não entra nos indicadores mesmo que tivesse registro validado.
        long eventoCanceladoId = criarEvento("EVENTO", "Evento Cancelado", passado, capitao);
        jdbc.update("INSERT INTO participacoes_eventos (evento_id, usuario_id, situacao, registrada_por_usuario_id, validado_por_usuario_id, validado_em) VALUES (?, ?, 'AUSENTE'::situacao_participacao, ?, ?, now())",
                eventoCanceladoId, membroChassi, capitao, capitao);
        jdbc.update("UPDATE eventos SET cancelado_em = now(), cancelado_por_usuario_id = ?, motivo_cancelamento = 'Chuva forte' WHERE id = ?",
                capitao, eventoCanceladoId);

        mvc.perform(json(post("/api/pessoas/eventos/{id}/participacoes/chamada", eventoCanceladoId), """
                {"itens":[{"usuarioId":%d,"situacao":"PRESENTE"}]}
                """.formatted(membroChassi)).session(login("capitao")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("EVENTO_CANCELADO"));

        // Indicadores: conta apenas 2 PRESENTES e 1 JUSTIFICADA do Evento ativo (ignora PREVISTA de reuniaoGestores e AUSENTE do Evento cancelado!).
        mvc.perform(get("/api/pessoas/indicadores").session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumoEquipe.presentesValidadas").value(2))
                .andExpect(jsonPath("$.resumoEquipe.ausentesValidadas").value(0))
                .andExpect(jsonPath("$.resumoEquipe.justificadasValidadas").value(1))
                .andExpect(jsonPath("$.resumoEquipe.frequenciaPercentual").value(100.0))
                .andExpect(jsonPath("$.resumoEquipe.totalMinutosValidados").value(0));
    }

    private long criarEvento(String tipo, String nome, OffsetDateTime inicioEm, Long responsavelPrincipalId) {
        return jdbc.queryForObject("""
                INSERT INTO eventos (tipo, nome, inicio_em, criado_por_usuario_id, responsavel_principal_usuario_id)
                VALUES (?::tipo_evento, ?, ?, ?, ?)
                RETURNING id
                """, Long.class, tipo, nome, inicioEm, capitao, responsavelPrincipalId);
    }
}
