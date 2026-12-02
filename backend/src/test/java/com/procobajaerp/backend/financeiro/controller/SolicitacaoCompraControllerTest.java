package com.procobajaerp.backend.financeiro.controller;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.procobajaerp.backend.TesteDeIntegracao;
import com.procobajaerp.backend.equipe.domain.Perfil;

/** Consultas, preparo de Revisões, Orçamentos, retirada, reenvio, cancelamento e sigilo RF32 (#71). */
class SolicitacaoCompraControllerTest extends TesteDeIntegracao {

    private long capitao;
    private long gestorFin;
    private long chassi;
    private long eletronica;
    private long membroChassi;
    private long colegaChassi;
    private long membroEletronica;

    @BeforeEach
    void cenarioBase() {
        capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        gestorFin = usuario("gestorfin", Perfil.GESTOR, null);
        gestorFinanceiro(gestorFin, capitao);

        chassi = subsistemaComLider("Chassi", "liderchassi");
        eletronica = subsistemaComLider("Eletrônica", "lidereletronica");
        usuario("gestorcomum", Perfil.GESTOR, chassi);
        membroChassi = usuario("membro-chassi", Perfil.MEMBRO, chassi);
        colegaChassi = usuario("colega-chassi", Perfil.MEMBRO, chassi);
        membroEletronica = usuario("membro-eletronica", Perfil.MEMBRO, eletronica);
        usuario("orientador", Perfil.ORIENTADOR, null);
    }

    @Test
    void integrantesCriamNoProprioSubsistemaECapitaoOuGestorCriaGeralECompartilhada() throws Exception {
        long f1 = criarFornecedor("membro-chassi", "MetalFreios Sul", "12345678000199");

        // Membro não vê dados fiscais do fornecedor; Gestor Financeiro vê.
        mvc.perform(get("/api/financeiro/fornecedores").session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value((int) f1))
                .andExpect(jsonPath("$[0].documentoFiscal").value(nullValue()));
        mvc.perform(post("/api/financeiro/fornecedores").session(login("orientador"))
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Bloqueado\"}"))
                .andExpect(status().isForbidden());

        // Membro de Chassi não pode criar para Eletrônica nem GERAL; Orientador não pode criar.
        mvc.perform(json(post("/api/financeiro/solicitacoes"), """
                {"titulo":"Outro subsistema","escopo":"SUBSISTEMAS","subsistemaIds":[%d]}
                """.formatted(eletronica)).session(login("membro-chassi")))
                .andExpect(status().isForbidden());
        mvc.perform(json(post("/api/financeiro/solicitacoes"), """
                {"titulo":"Geral","escopo":"GERAL","subsistemaIds":[]}
                """).session(login("liderchassi")))
                .andExpect(status().isForbidden());
        mvc.perform(json(post("/api/financeiro/solicitacoes"), """
                {"titulo":"Orientador","escopo":"GERAL","subsistemaIds":[]}
                """).session(login("orientador")))
                .andExpect(status().isForbidden());

        // Membro cria rascunho em PLANEJADA no próprio Subsistema sem completar Orçamentos.
        mvc.perform(json(post("/api/financeiro/solicitacoes"), """
                {"titulo":"Pastilhas e discos","escopo":"SUBSISTEMAS","subsistemaIds":[%d],
                 "itens":[{"descricao":"Disco 220mm","quantidade":2,"unidade":"un","valorUnitarioEstimadoCentavos":24500}]}
                """.formatted(chassi)).session(login("membro-chassi")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PLANEJADA"))
                .andExpect(jsonPath("$.revisaoAtual").value(1))
                .andExpect(jsonPath("$.valoresAutorizados").value(true))
                .andExpect(jsonPath("$.requisitosEnvioPendentes.prontaParaEnvio").value(false))
                .andExpect(jsonPath("$.requisitosEnvioPendentes.fornecedoresValidos").value(0));

        // Gestor comum cria Solicitação compartilhada entre dois Subsistemas.
        mvc.perform(json(post("/api/financeiro/solicitacoes"), """
                {"titulo":"Tubos estruturais","escopo":"SUBSISTEMAS","subsistemaIds":[%d,%d]}
                """.formatted(chassi, eletronica)).session(login("gestorcomum")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.compartilhada").value(true))
                .andExpect(jsonPath("$.subsistemas", hasSize(2)));
    }

    @Test
    void exigeTresFornecedoresDistintosECoberturaCompletaDosItensAntesDeEnviar() throws Exception {
        long f1 = criarFornecedor("capitao", "Fornecedor A", "111");
        long f2 = criarFornecedor("capitao", "Fornecedor B", "222");
        long f3 = criarFornecedor("capitao", "Fornecedor C", "333");

        String criadaJson = mvc.perform(json(post("/api/financeiro/solicitacoes"), """
                {"titulo":"Rolamentos e retentores","escopo":"SUBSISTEMAS","subsistemaIds":[%d],
                 "itens":[
                   {"descricao":"Rolamento 6205","quantidade":4,"unidade":"un","valorUnitarioEstimadoCentavos":3500},
                   {"descricao":"Retentor eixo","quantidade":2,"unidade":"un","valorUnitarioEstimadoCentavos":1800}
                 ]}
                """.formatted(chassi)).session(login("membro-chassi")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long solicitacaoId = ((Number) JsonPath.read(criadaJson, "$.id")).longValue();
        long item1 = ((Number) JsonPath.read(criadaJson, "$.itens[0].id")).longValue();
        long item2 = ((Number) JsonPath.read(criadaJson, "$.itens[1].id")).longValue();

        // Moeda diferente de BRL retorna 422.
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/orcamentos", solicitacaoId), """
                {"fornecedorId":%d,"linkOrcamento":"https://a.test/1","valorTotalCentavos":20000,"moeda":"USD","itemIds":[%d,%d]}
                """.formatted(f1, item1, item2)).session(login("membro-chassi")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("MOEDA_NAO_SUPORTADA"));

        // Dois orçamentos completos de f1 e um incompleto de f2 (sem item2) -> envio falha com diagnóstico 422.
        adicionarOrcamento("membro-chassi", solicitacaoId, f1, 18000, List.of(item1, item2));
        long orcDuplicadoF1 = adicionarOrcamento("membro-chassi", solicitacaoId, f1, 19500, List.of(item1, item2));
        adicionarOrcamento("membro-chassi", solicitacaoId, f2, 14000, List.of(item1));

        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/envio", solicitacaoId), "{}")
                        .session(login("membro-chassi")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("REVISAO_INCOMPLETA_PARA_ENVIO"))
                .andExpect(jsonPath("$.fornecedoresValidos").value(1))
                .andExpect(jsonPath("$.minimoFornecedores").value(3))
                .andExpect(jsonPath("$.itensSemCoberturaCompleta").value(contains((int) item2)));

        // Ajustar f2 para cobrir os 2 itens, trocar quantidade do item1 (que recalcula/limpa vínculo sem quebrar FK),
        // completar f2 e f3 e enviar com sucesso.
        mvc.perform(delete("/api/financeiro/solicitacoes/{id}/orcamentos/{orcId}", solicitacaoId, orcDuplicadoF1)
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
                        .session(login("membro-chassi")))
                .andExpect(status().isOk());

        mvc.perform(json(put("/api/financeiro/solicitacoes/{id}", solicitacaoId), """
                {"titulo":"Rolamentos e retentores","escopo":"SUBSISTEMAS","subsistemaIds":[%d],
                 "itens":[
                   {"id":%d,"descricao":"Rolamento 6205","quantidade":6,"unidade":"un","valorUnitarioEstimadoCentavos":3500},
                   {"id":%d,"descricao":"Retentor eixo","quantidade":2,"unidade":"un","valorUnitarioEstimadoCentavos":1800}
                 ]}
                """.formatted(chassi, item1, item2)).session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requisitosEnvioPendentes.prontaParaEnvio").value(false));

        long orcF1 = ((Number) JsonPath.read(mvc.perform(get("/api/financeiro/solicitacoes/{id}", solicitacaoId)
                        .session(login("membro-chassi"))).andReturn().getResponse().getContentAsString(),
                "$.orcamentos[0].id")).longValue();
        long orcF2 = ((Number) JsonPath.read(mvc.perform(get("/api/financeiro/solicitacoes/{id}", solicitacaoId)
                        .session(login("membro-chassi"))).andReturn().getResponse().getContentAsString(),
                "$.orcamentos[1].id")).longValue();
        editarOrcamento("membro-chassi", solicitacaoId, orcF1, f1, 24000, List.of(item1, item2));
        editarOrcamento("membro-chassi", solicitacaoId, orcF2, f2, 23000, List.of(item1, item2));
        adicionarOrcamento("membro-chassi", solicitacaoId, f3, 25500, List.of(item1, item2));

        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/envio", solicitacaoId), "{}")
                        .session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AGUARDANDO_APROVACAO"))
                .andExpect(jsonPath("$.enviadaEm").value(notNullValue()));

        // Revisão enviada torna-se imutável (409).
        mvc.perform(json(put("/api/financeiro/solicitacoes/{id}", solicitacaoId), """
                {"titulo":"Alterada após envio","escopo":"SUBSISTEMAS","subsistemaIds":[%d]}
                """.formatted(chassi)).session(login("membro-chassi")))
                .andExpect(status().isConflict());
    }

    @Test
    void retiradaCorrecaoAposReprovacaoECancelamentoPreservamRevisoesEDecisoesAnteriores() throws Exception {
        long f1 = criarFornecedor("capitao", "F1", null);
        long f2 = criarFornecedor("capitao", "F2", null);
        long f3 = criarFornecedor("capitao", "F3", null);

        long id = criarEEnviarSolicitacao("membro-chassi", chassi, f1, f2, f3);

        // Retira da análise -> abre Revisão 2 em PLANEJADA preservando a Revisão 1 enviada.
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/retirada", id), "{\"motivo\":\"Ajustar frete\"}")
                        .session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PLANEJADA"))
                .andExpect(jsonPath("$.revisaoAtual").value(2))
                .andExpect(jsonPath("$.orcamentos", hasSize(3)));

        // Reenvia Revisão 2.
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/envio", id), "{}")
                        .session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AGUARDANDO_APROVACAO"));

        // Simula uma reprovação registrada na Revisão 2 (fluxo completo da decisão será na #99).
        jdbc.update("""
                INSERT INTO aprovacoes_compra (solicitacao_id, revisao_solicitacao, papel_aprovador,
                    aprovador_usuario_id, decisao, justificativa)
                VALUES (?, 2, 'GESTOR_FINANCEIRO'::papel_aprovador, ?, 'REPROVADA'::decisao_aprovacao,
                    'Frete acima do limite R$ 400,00')""", id, gestorFin);
        jdbc.update("UPDATE solicitacoes_compra SET status = 'REPROVADA'::status_compra WHERE id = ?", id);
        jdbc.update("""
                INSERT INTO historico_solicitacoes_compra (solicitacao_id, revisao_solicitacao, status_anterior,
                    status_novo, motivo, alterado_por_usuario_id)
                VALUES (?, 2, 'AGUARDANDO_APROVACAO'::status_compra, 'REPROVADA'::status_compra,
                    'Frete acima do limite R$ 400,00', ?)""", id, gestorFin);

        // Enquanto REPROVADA e corrigível, Solicitante ainda vê justificativa e valores, e abre Revisão 3.
        mvc.perform(get("/api/financeiro/solicitacoes/{id}/historico", id).session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valoresAutorizados").value(true))
                .andExpect(jsonPath("$.revisoes[1].decisoes[0].papel").value("GESTOR_FINANCEIRO"))
                .andExpect(jsonPath("$.revisoes[1].decisoes[0].justificativa")
                        .value("Frete acima do limite R$ 400,00"));

        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/nova-revisao", id), "{}")
                        .session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PLANEJADA"))
                .andExpect(jsonPath("$.revisaoAtual").value(3));

        // Cancela com motivo obrigatório e confere que a justificativa e os preços passam a ser suprimidos para o Solicitante.
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/cancelamento", id),
                        "{\"motivo\":\"Projeto alterado para usar peça em estoque (R$ 500,00 economizados)\"}")
                        .session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELADA"))
                .andExpect(jsonPath("$.valoresAutorizados").value(false))
                .andExpect(jsonPath("$.orcamentos").value(empty()))
                .andExpect(jsonPath("$.itens[0].valorUnitarioEstimadoCentavos").value(nullValue()));

        mvc.perform(get("/api/financeiro/solicitacoes/{id}/historico", id).session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valoresAutorizados").value(false))
                .andExpect(jsonPath("$.revisoes", hasSize(3)))
                .andExpect(jsonPath("$.revisoes[1].decisoes").value(empty()))
                .andExpect(jsonPath("$.historicoStatus[0].motivo").value(nullValue()));
    }

    @Test
    void aplicaSigiloRF32EntreSubsistemasPerfisEAposPagamento() throws Exception {
        long f1 = criarFornecedor("capitao", "F1", null);
        long f2 = criarFornecedor("capitao", "F2", null);
        long f3 = criarFornecedor("capitao", "F3", null);

        long idChassi = criarEEnviarSolicitacao("membro-chassi", chassi, f1, f2, f3);

        // Solicitante vê tudo enquanto aberta.
        mvc.perform(get("/api/financeiro/solicitacoes/{id}", idChassi).session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valoresAutorizados").value(true))
                .andExpect(jsonPath("$.orcamentos", hasSize(3)))
                .andExpect(jsonPath("$.itens[0].valorUnitarioEstimadoCentavos").value(24500));

        // Colega do mesmo subsistema, Gestor sem papel financeiro e Orientador veem itens/status, SEM valores/links/orçamentos.
        for (String usuarioSemSigilo : List.of("colega-chassi", "gestorcomum", "orientador")) {
            mvc.perform(get("/api/financeiro/solicitacoes/{id}", idChassi).session(login(usuarioSemSigilo)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.valoresAutorizados").value(false))
                    .andExpect(jsonPath("$.orcamentos").value(empty()))
                    .andExpect(jsonPath("$.itens[0].descricao").value("Disco 220mm"))
                    .andExpect(jsonPath("$.itens[0].valorUnitarioEstimadoCentavos").value(nullValue()))
                    .andExpect(jsonPath("$.itens[0].linkReferencia").value(nullValue()));
        }

        // Membro de outro Subsistema recebe 404 na consulta direta e não lista a Solicitação.
        mvc.perform(get("/api/financeiro/solicitacoes/{id}", idChassi).session(login("membro-eletronica")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/financeiro/solicitacoes/{id}/historico", idChassi).session(login("membro-eletronica")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/financeiro/solicitacoes").session(login("membro-eletronica")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(empty()));

        // opcoes esconde gestorFinanceiroAtual para quem não tem visibilidade sobre Gestores.
        mvc.perform(get("/api/financeiro/opcoes").session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gestorFinanceiroAtual").value(nullValue()))
                .andExpect(jsonPath("$.capacidades.podeSolicitarCompra").value(true));
        mvc.perform(get("/api/financeiro/opcoes").session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gestorFinanceiroAtual.id").value((int) gestorFin));

        // Simula pagamento concluído (REALIZADA_PAGA): Solicitante perde acesso a valores/referências,
        // mas Capitão e Gestor Financeiro continuam vendo.
        jdbc.update("UPDATE solicitacoes_compra SET status = 'REALIZADA_PAGA'::status_compra WHERE id = ?", idChassi);
        jdbc.update("""
                INSERT INTO compras (solicitacao_id, revisao_aprovada, orcamento_escolhido_id, realizada_em, referencia_pagamento)
                VALUES (?, 1, (SELECT min(id) FROM orcamentos_compra WHERE solicitacao_id = ?), now(), 'PIX-SIGILOSO')""",
                idChassi, idChassi);

        mvc.perform(get("/api/financeiro/solicitacoes/{id}", idChassi).session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valoresAutorizados").value(false))
                .andExpect(jsonPath("$.orcamentos").value(empty()))
                .andExpect(jsonPath("$.compra.referenciaPagamento").value(nullValue()))
                .andExpect(jsonPath("$.compra.valorAprovadoCentavos").value(nullValue()));

        mvc.perform(get("/api/financeiro/solicitacoes/{id}", idChassi).session(login("gestorfin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valoresAutorizados").value(true))
                .andExpect(jsonPath("$.orcamentos", hasSize(3)))
                .andExpect(jsonPath("$.compra.referenciaPagamento").value("PIX-SIGILOSO"))
                .andExpect(jsonPath("$.compra.valorAprovadoCentavos").value(notNullValue()));

        // Também bloqueia membro-chassi após perda de sigilo via coleção /api/financeiro/solicitacoes.
        mvc.perform(get("/api/financeiro/solicitacoes").session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].valoresAutorizados").value(false))
                .andExpect(jsonPath("$[0].valorReferenciaCentavos").value(nullValue()))
                .andExpect(jsonPath("$[0].orcamentosCount").value(0));

        // Subsistema inativo: Orientador não enxerga se todos os Subsistemas estiverem inativos.
        long aero = subsistemaComLider("Aerodinâmica", "lideraero");
        String criadaInativa = mvc.perform(json(post("/api/financeiro/solicitacoes"), """
                {"titulo":"Asa traseira","escopo":"SUBSISTEMAS","subsistemaIds":[%d]}
                """.formatted(aero)).session(login("capitao")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long idInativo = ((Number) JsonPath.read(criadaInativa, "$.id")).longValue();
        jdbc.update("UPDATE subsistemas SET ativo = false, lider_usuario_id = null WHERE id = ?", aero);
        mvc.perform(get("/api/financeiro/solicitacoes/{id}", idInativo).session(login("orientador")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/financeiro/solicitacoes").session(login("orientador")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(contains((int) idChassi)))
                .andExpect(jsonPath("$[0].subsistemas[*].id").value(containsInAnyOrder((int) chassi)));
    }

    private long criarFornecedor(String apelido, String nome, String doc) throws Exception {
        String body = doc == null
                ? "{\"nome\":\"%s\"}".formatted(nome)
                : "{\"nome\":\"%s\",\"documentoFiscal\":\"%s\"}".formatted(nome, doc);
        String jsonResp = mvc.perform(json(post("/api/financeiro/fornecedores"), body).session(login(apelido)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(jsonResp, "$.id")).longValue();
    }

    private long adicionarOrcamento(String apelido, long solicitacaoId, long fornecedorId, long valorCentavos,
            List<Long> itemIds) throws Exception {
        String resp = mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/orcamentos", solicitacaoId), """
                {"fornecedorId":%d,"linkOrcamento":"https://forn.test/%d","valorTotalCentavos":%d,"moeda":"BRL","itemIds":%s}
                """.formatted(fornecedorId, fornecedorId, valorCentavos, itemIds)).session(login(apelido)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(resp, "$.orcamentos[*].id");
        return ids.get(ids.size() - 1).longValue();
    }

    private ResultActions editarOrcamento(String apelido, long solicitacaoId, long orcamentoId, long fornecedorId,
            long valorCentavos, List<Long> itemIds) throws Exception {
        return mvc.perform(json(
                put("/api/financeiro/solicitacoes/{id}/orcamentos/{orcId}", solicitacaoId, orcamentoId), """
                {"fornecedorId":%d,"linkOrcamento":"https://forn.test/%d","valorTotalCentavos":%d,"moeda":"BRL","itemIds":%s}
                """.formatted(fornecedorId, fornecedorId, valorCentavos, itemIds)).session(login(apelido)))
                .andExpect(status().isOk());
    }

    private long criarEEnviarSolicitacao(String apelido, long subsistemaId, long f1, long f2, long f3)
            throws Exception {
        String criada = mvc.perform(json(post("/api/financeiro/solicitacoes"), """
                {"titulo":"Conjunto de freio","escopo":"SUBSISTEMAS","subsistemaIds":[%d],
                 "itens":[{"descricao":"Disco 220mm","quantidade":2,"unidade":"un",
                           "linkReferencia":"https://ref.test/disco","valorUnitarioEstimadoCentavos":24500}]}
                """.formatted(subsistemaId)).session(login(apelido)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(criada, "$.id")).longValue();
        long itemId = ((Number) JsonPath.read(criada, "$.itens[0].id")).longValue();
        adicionarOrcamento(apelido, id, f1, 50000, List.of(itemId));
        adicionarOrcamento(apelido, id, f2, 52000, List.of(itemId));
        adicionarOrcamento(apelido, id, f3, 54000, List.of(itemId));
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/envio", id), "{}").session(login(apelido)))
                .andExpect(status().isOk());
        return id;
    }
}
