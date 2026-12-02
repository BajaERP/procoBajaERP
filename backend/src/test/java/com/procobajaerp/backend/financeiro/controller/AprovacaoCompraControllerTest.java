package com.procobajaerp.backend.financeiro.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.JsonPath;
import com.procobajaerp.backend.TesteDeIntegracao;
import com.procobajaerp.backend.equipe.domain.Perfil;

/** Deliberações de Capitão e Gestor Financeiro, divergência, reprovação e troca de titular (#99). */
class AprovacaoCompraControllerTest extends TesteDeIntegracao {

    private long capitao;
    private long gestorFin;
    private long chassi;
    private long f1;
    private long f2;
    private long f3;

    @BeforeEach
    void cenarioBase() {
        capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        gestorFin = usuario("gestorfin", Perfil.GESTOR, null);
        gestorFinanceiro(gestorFin, capitao);

        chassi = subsistemaComLider("Chassi", "liderchassi");
        usuario("gestorcomum", Perfil.GESTOR, chassi);
        usuario("membro-chassi", Perfil.MEMBRO, chassi);
        usuario("orientador", Perfil.ORIENTADOR, null);

        f1 = criarFornecedor("Fornecedor A");
        f2 = criarFornecedor("Fornecedor B");
        f3 = criarFornecedor("Fornecedor C");
    }

    @Test
    void aplicaAutorizacaoValidacoesReprovacaoPreservandoHistorico() throws Exception {
        SoliCen c = criarSolicitacaoEmAnalise("membro-chassi");

        // Perfis sem papel aprovador recebem 403.
        for (String apelido : List.of("gestorcomum", "liderchassi", "membro-chassi", "orientador")) {
            mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/decisoes", c.id()), """
                    {"decisao":"APROVADA","orcamentoId":%d}
                    """.formatted(c.orc1())).session(login(apelido)))
                    .andExpect(status().isForbidden());
        }

        // Validações 422.
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/decisoes", c.id()), """
                {"decisao":"APROVADA"}
                """).session(login("capitao")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("ORCAMENTO_OBRIGATORIO"));

        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/decisoes", c.id()), """
                {"decisao":"REPROVADA","justificativa":"   "}
                """).session(login("capitao")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("JUSTIFICATIVA_OBRIGATORIA"));

        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/decisoes", c.id()), """
                {"decisao":"REPROVADA","orcamentoId":%d,"justificativa":"Valor alto"}
                """.formatted(c.orc1())).session(login("capitao")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("ORCAMENTO_NAO_APLICAVEL_EM_REPROVACAO"));

        // Orçamento de outra Solicitação é rejeitado (422).
        SoliCen outra = criarSolicitacaoEmAnalise("capitao");
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/decisoes", c.id()), """
                {"decisao":"APROVADA","orcamentoId":%d}
                """.formatted(outra.orc1())).session(login("capitao")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("ORCAMENTO_FORA_DA_REVISAO"));

        // Capitão aprova primeiro; Gestor Financeiro reprova imediatamente com justificativa.
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/decisoes", c.id()), """
                {"decisao":"APROVADA","orcamentoId":%d}
                """.formatted(c.orc1())).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AGUARDANDO_APROVACAO"))
                .andExpect(jsonPath("$.aprovacao.pendenteCapitao").value(false))
                .andExpect(jsonPath("$.aprovacao.pendenteFinanceiro").value(true))
                .andExpect(jsonPath("$.compra").value(nullValue()));

        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/decisoes", c.id()), """
                {"decisao":"REPROVADA","justificativa":"Frete acima do teto permitido"}
                """).session(login("gestorfin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REPROVADA"))
                .andExpect(jsonPath("$.compra").value(nullValue()))
                .andExpect(jsonPath("$.aprovacao.decisoes", hasSize(2)));

        // Revisão reprovada não aceita novas decisões (409).
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/decisoes", c.id()), """
                {"decisao":"APROVADA","orcamentoId":%d}
                """.formatted(c.orc2())).session(login("capitao")))
                .andExpect(status().isConflict());

        // Nova Revisão preserva decisões da Revisão 1 no histórico.
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/nova-revisao", c.id()), "{}")
                        .session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revisaoAtual").value(2))
                .andExpect(jsonPath("$.status").value("PLANEJADA"));

        mvc.perform(get("/api/financeiro/solicitacoes/{id}/historico", c.id).session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revisoes[0].decisoes", hasSize(2)))
                .andExpect(jsonPath("$.revisoes[0].decisoes[1].decisao").value("REPROVADA"))
                .andExpect(jsonPath("$.revisoes[0].decisoes[1].justificativa")
                        .value("Frete acima do teto permitido"));
    }

    @Test
    void mantemAguardandoQuandoDivergemEFechaCompraAoConvergir() throws Exception {
        SoliCen c = criarSolicitacaoEmAnalise("membro-chassi");

        // Capitão aprova orc1, Gestor Financeiro aprova orc2 -> divergenciaOrcamento = true.
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/decisoes", c.id()), """
                {"decisao":"APROVADA","orcamentoId":%d}
                """.formatted(c.orc1())).session(login("capitao")))
                .andExpect(status().isOk());

        // Reenvio idêntico do mesmo titular retorna 409.
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/decisoes", c.id()), """
                {"decisao":"APROVADA","orcamentoId":%d}
                """.formatted(c.orc1())).session(login("capitao")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("DECISAO_DUPLICADA"));

        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/decisoes", c.id()), """
                {"decisao":"APROVADA","orcamentoId":%d}
                """.formatted(c.orc2())).session(login("gestorfin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AGUARDANDO_APROVACAO"))
                .andExpect(jsonPath("$.aprovacao.divergenciaOrcamento").value(true))
                .andExpect(jsonPath("$.aprovacao.pendenteCapitao").value(false))
                .andExpect(jsonPath("$.aprovacao.pendenteFinanceiro").value(false))
                .andExpect(jsonPath("$.compra").value(nullValue()));

        // Gestor Financeiro converge para orc1 -> aprova conjuntamente na mesma transação.
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/decisoes", c.id()), """
                {"decisao":"APROVADA","orcamentoId":%d}
                """.formatted(c.orc1())).session(login("gestorfin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APROVADA"))
                .andExpect(jsonPath("$.aprovacao.divergenciaOrcamento").value(false))
                .andExpect(jsonPath("$.aprovacao.decisoes", hasSize(3)))
                .andExpect(jsonPath("$.aprovacao.decisoes[1].vigente").value(false))
                .andExpect(jsonPath("$.aprovacao.decisoes[1].substituidaPorTrocaTitular").value(false))
                .andExpect(jsonPath("$.aprovacao.decisoes[2].vigente").value(true))
                .andExpect(jsonPath("$.compra.id").value(notNullValue()))
                .andExpect(jsonPath("$.compra.revisaoAprovada").value(1))
                .andExpect(jsonPath("$.compra.orcamentoEscolhido.id").value((int) c.orc1()));
    }

    @Test
    void exigeNovoTitularNaRevisaoPendenteEPreservaCompraJaAprovada() throws Exception {
        SoliCen pendente = criarSolicitacaoEmAnalise("membro-chassi");
        SoliCen aprovadaAntesDaTroca = criarSolicitacaoEmAnalise("membro-chassi");

        // Aprova integralmente a segunda Solicitação antes das trocas.
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/decisoes", aprovadaAntesDaTroca.id()), """
                {"decisao":"APROVADA","orcamentoId":%d}
                """.formatted(aprovadaAntesDaTroca.orc1())).session(login("capitao")))
                .andExpect(status().isOk());
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/decisoes", aprovadaAntesDaTroca.id()), """
                {"decisao":"APROVADA","orcamentoId":%d}
                """.formatted(aprovadaAntesDaTroca.orc1())).session(login("gestorfin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APROVADA"));

        // Na pendente, Capitão atual aprova orc1 e Gestor Financeiro aprova orc2.
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/decisoes", pendente.id()), """
                {"decisao":"APROVADA","orcamentoId":%d}
                """.formatted(pendente.orc1())).session(login("capitao")))
                .andExpect(status().isOk());
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/decisoes", pendente.id()), """
                {"decisao":"APROVADA","orcamentoId":%d}
                """.formatted(pendente.orc2())).session(login("gestorfin")))
                .andExpect(status().isOk());

        // Simula ausência temporária de Gestor Financeiro e sucessão de Capitão.
        jdbc.update("UPDATE usuarios SET subsistema_id = null WHERE id = ?", gestorFin);
        jdbc.update("UPDATE usuarios SET perfil_id = (SELECT id FROM perfis WHERE nome = 'MEMBRO'), subsistema_id = ? WHERE id = ?",
                chassi, capitao);
        long novoCapitao = usuario("novo-capitao", Perfil.CAPITAO_ADMIN, null);

        mvc.perform(get("/api/financeiro/solicitacoes/{id}", pendente.id()).session(login("novo-capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aprovacao.gestorFinanceiroAusente").value(true))
                .andExpect(jsonPath("$.aprovacao.pendenteCapitao").value(true))
                .andExpect(jsonPath("$.aprovacao.pendenteFinanceiro").value(true))
                .andExpect(jsonPath("$.aprovacao.decisoes[0].vigente").value(false))
                .andExpect(jsonPath("$.aprovacao.decisoes[0].substituidaPorTrocaTitular").value(true))
                .andExpect(jsonPath("$.aprovacao.decisoes[1].vigente").value(false))
                .andExpect(jsonPath("$.aprovacao.decisoes[1].substituidaPorTrocaTitular").value(true));

        // Novo Capitão aprova orc2; ainda assim não fecha enquanto Gestor Financeiro estiver ausente.
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/decisoes", pendente.id()), """
                {"decisao":"APROVADA","orcamentoId":%d}
                """.formatted(pendente.orc2())).session(login("novo-capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AGUARDANDO_APROVACAO"))
                .andExpect(jsonPath("$.aprovacao.gestorFinanceiroAusente").value(true))
                .andExpect(jsonPath("$.aprovacao.pendenteCapitao").value(false))
                .andExpect(jsonPath("$.aprovacao.pendenteFinanceiro").value(true));

        // Novo Gestor Financeiro assume o vínculo e aprova orc2 -> fecha a Compra.
        long novoGestorFin = usuario("novo-gestorfin", Perfil.GESTOR, null);
        gestorFinanceiro(novoGestorFin, novoCapitao);
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/decisoes", pendente.id()), """
                {"decisao":"APROVADA","orcamentoId":%d}
                """.formatted(pendente.orc2())).session(login("novo-gestorfin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APROVADA"))
                .andExpect(jsonPath("$.aprovacao.gestorFinanceiroAusente").value(false))
                .andExpect(jsonPath("$.aprovacao.decisoes", hasSize(4)))
                .andExpect(jsonPath("$.compra.orcamentoEscolhido.id").value((int) pendente.orc2()));

        // Compra já APROVADA antes das trocas conserva aprovação e vigência histórica.
        mvc.perform(get("/api/financeiro/solicitacoes/{id}", aprovadaAntesDaTroca.id()).session(login("novo-capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APROVADA"))
                .andExpect(jsonPath("$.compra.orcamentoEscolhido.id").value((int) aprovadaAntesDaTroca.orc1()))
                .andExpect(jsonPath("$.aprovacao.decisoes[0].vigente").value(true))
                .andExpect(jsonPath("$.aprovacao.decisoes[0].substituidaPorTrocaTitular").value(false))
                .andExpect(jsonPath("$.aprovacao.decisoes[1].vigente").value(true))
                .andExpect(jsonPath("$.aprovacao.decisoes[1].substituidaPorTrocaTitular").value(false));
    }

    private long criarFornecedor(String nome) {
        return jdbc.queryForObject(
                "INSERT INTO fornecedores (nome, ativo) VALUES (?, true) RETURNING id",
                Long.class, nome);
    }

    private SoliCen criarSolicitacaoEmAnalise(String apelido) throws Exception {
        String resp = mvc.perform(json(post("/api/financeiro/solicitacoes"), """
                {"titulo":"Molinete de partida","escopo":"SUBSISTEMAS","subsistemaIds":[%d],
                 "itens":[{"descricao":"Parafuso M10","quantidade":4,"unidade":"un","valorUnitarioEstimadoCentavos":1500}]}
                """.formatted(chassi)).session(login(apelido)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(resp, "$.id")).longValue();
        long itemId = ((Number) JsonPath.read(resp, "$.itens[0].id")).longValue();
        long orc1 = addOrc(apelido, id, f1, 6000, itemId);
        long orc2 = addOrc(apelido, id, f2, 6200, itemId);
        addOrc(apelido, id, f3, 6400, itemId);
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/envio", id), "{}").session(login(apelido)))
                .andExpect(status().isOk());
        return new SoliCen(id, orc1, orc2);
    }

    private long addOrc(String apelido, long solicitacaoId, long fornecedorId, long valor, long itemId) throws Exception {
        String resp = mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/orcamentos", solicitacaoId), """
                {"fornecedorId":%d,"linkOrcamento":"https://forn.test/%d","valorTotalCentavos":%d,"moeda":"BRL","itemIds":[%d]}
                """.formatted(fornecedorId, fornecedorId, valor, itemId)).session(login(apelido)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(resp, "$.orcamentos[*].id");
        return ids.get(ids.size() - 1).longValue();
    }

    private record SoliCen(long id, long orc1, long orc2) {
    }
}
