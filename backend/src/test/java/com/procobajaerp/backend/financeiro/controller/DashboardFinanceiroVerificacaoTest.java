package com.procobajaerp.backend.financeiro.controller;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import com.jayway.jsonpath.JsonPath;
import com.procobajaerp.backend.TesteDeIntegracao;
import com.procobajaerp.backend.equipe.domain.Perfil;

/**
 * Verificação de contrato do cartão de Saldo e Previsão de Caixa do Dashboard (#180) em
 * {@code GET /api/financeiro/resumo}: acesso restrito a Capitão/Gestor Financeiro, estado vazio com zero
 * explícito, separação efetivo/pendente/projetado, contadores de fila de compras e {@code gestorFinanceiroAusente}.
 */
class DashboardFinanceiroVerificacaoTest extends TesteDeIntegracao {

    private long capitao;
    private long gestorFin;
    private long chassi;
    private long catEntrada;
    private long catSaida;
    private long f1;
    private long f2;
    private long f3;

    @BeforeEach
    void prepararCenario() {
        capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        gestorFin = usuario("gestorfin", Perfil.GESTOR, null);

        chassi = subsistemaComLider("Chassi", "liderchassi");
        usuario("gestorcomum", Perfil.GESTOR, chassi);
        usuario("membro-chassi", Perfil.MEMBRO, chassi);
        usuario("orientador", Perfil.ORIENTADOR, null);

        catEntrada = jdbc.queryForObject("""
                INSERT INTO categorias_financeiras (nome, tipo, ativo)
                VALUES ('Patrocínio', 'ENTRADA'::tipo_movimentacao, true)
                RETURNING id""", Long.class);
        catSaida = jdbc.queryForObject("""
                INSERT INTO categorias_financeiras (nome, tipo, ativo)
                VALUES ('Insumos', 'SAIDA'::tipo_movimentacao, true)
                RETURNING id""", Long.class);

        f1 = criarFornecedor("Fornecedor A");
        f2 = criarFornecedor("Fornecedor B");
        f3 = criarFornecedor("Fornecedor C");
    }

    @Test
    void resumoCaixaSeparaSaldosContaFilasDeCompraSinalizaAusenciaEAplicaPermissaoEstrita() throws Exception {
        MockHttpSession sessaoCapitao = login("capitao");

        // Sem sessão -> 401.
        mvc.perform(get("/api/financeiro/resumo"))
                .andExpect(status().isUnauthorized());

        // Sem Gestor Financeiro designado e sem movimentações -> zero explícito + gestorFinanceiroAusente = true.
        mvc.perform(get("/api/financeiro/resumo").session(sessaoCapitao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldoEfetivoCentavos").value(0))
                .andExpect(jsonPath("$.saldoPrevistoPendenteCentavos").value(0))
                .andExpect(jsonPath("$.saldoProjetadoCentavos").value(0))
                .andExpect(jsonPath("$.possuiMovimentacoesAtivas").value(false))
                .andExpect(jsonPath("$.possuiPrevisoesPendentes").value(false))
                .andExpect(jsonPath("$.comprasAguardandoAprovacao").value(0))
                .andExpect(jsonPath("$.comprasAprovadasAguardandoPagamento").value(0))
                .andExpect(jsonPath("$.gestorFinanceiroAusente").value(true))
                .andExpect(jsonPath("$.calculadoEm").value(notNullValue()));

        // Designa Gestor Financeiro ativo -> gestorFinanceiroAusente = false e rota liberada para gestorfin.
        gestorFinanceiro(gestorFin, capitao);
        MockHttpSession sessaoGestorFin = login("gestorfin");
        mvc.perform(get("/api/financeiro/resumo").session(sessaoGestorFin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gestorFinanceiroAusente").value(false));

        // Movimentações: Entrada ativa (300000), Saída ativa (75000), Saída cancelada (50000 ignorada).
        mvc.perform(json(post("/api/financeiro/movimentacoes"), """
                {"tipo":"ENTRADA","categoriaId":%d,"valorCentavos":300000,"dataMovimentacao":"2026-12-01","descricao":"Cota equipe"}
                """.formatted(catEntrada)).session(sessaoGestorFin))
                .andExpect(status().isCreated());
        mvc.perform(json(post("/api/financeiro/movimentacoes"), """
                {"tipo":"SAIDA","categoriaId":%d,"valorCentavos":75000,"dataMovimentacao":"2026-12-02","descricao":"Chapas aço"}
                """.formatted(catSaida)).session(sessaoGestorFin))
                .andExpect(status().isCreated());
        String movCanc = mvc.perform(json(post("/api/financeiro/movimentacoes"), """
                {"tipo":"SAIDA","categoriaId":%d,"valorCentavos":50000,"dataMovimentacao":"2026-12-02","descricao":"Lançamento duplicado"}
                """.formatted(catSaida)).session(sessaoGestorFin))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        mvc.perform(json(post("/api/financeiro/movimentacoes/{id}/cancelamento", ((Number) JsonPath.read(movCanc, "$.id")).longValue()), """
                {"motivo":"Duplicado"}
                """).session(sessaoCapitao))
                .andExpect(status().isOk());

        // Previsões pendentes: Entrada (120000), Saída (40000), mais uma cancelada (90000 ignorada).
        mvc.perform(json(post("/api/financeiro/previsoes"), """
                {"tipo":"ENTRADA","categoriaId":%d,"valorEstimadoCentavos":120000,"dataPrevista":"2026-12-20","descricao":"Patrocínio"}
                """.formatted(catEntrada)).session(sessaoGestorFin))
                .andExpect(status().isCreated());
        mvc.perform(json(post("/api/financeiro/previsoes"), """
                {"tipo":"SAIDA","categoriaId":%d,"valorEstimadoCentavos":40000,"dataPrevista":"2026-12-22","descricao":"Frete"}
                """.formatted(catSaida)).session(sessaoGestorFin))
                .andExpect(status().isCreated());
        String prevCanc = mvc.perform(json(post("/api/financeiro/previsoes"), """
                {"tipo":"SAIDA","categoriaId":%d,"valorEstimadoCentavos":90000,"dataPrevista":"2026-12-25","descricao":"Descartada"}
                """.formatted(catSaida)).session(sessaoCapitao))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        mvc.perform(json(post("/api/financeiro/previsoes/{id}/cancelamento", ((Number) JsonPath.read(prevCanc, "$.id")).longValue()), """
                {"motivo":"Cancelada"}
                """).session(sessaoCapitao))
                .andExpect(status().isOk());

        // Fila de compras: 1 AGUARDANDO_APROVACAO e 1 APROVADA (aguardando pagamento).
        criarSolicitacaoEnviada(sessaoCapitao, "Parafusos M8", 12000);
        long solAprovadaId = criarSolicitacaoEnviada(sessaoCapitao, "Rolamentos", 25000);
        long orcId = ((Number) JsonPath.read(
                mvc.perform(get("/api/financeiro/solicitacoes/{id}", solAprovadaId).session(sessaoCapitao))
                        .andReturn().getResponse().getContentAsString(),
                "$.orcamentos[0].id")).longValue();
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/decisoes", solAprovadaId), """
                {"decisao":"APROVADA","orcamentoId":%d}
                """.formatted(orcId)).session(sessaoCapitao))
                .andExpect(status().isOk());
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/decisoes", solAprovadaId), """
                {"decisao":"APROVADA","orcamentoId":%d}
                """.formatted(orcId)).session(sessaoGestorFin))
                .andExpect(status().isOk());

        // Verificação consolidada do resumo financeiro para o cartão do Dashboard.
        mvc.perform(get("/api/financeiro/resumo").session(sessaoGestorFin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEntradasAtivasCentavos").value(300000))
                .andExpect(jsonPath("$.totalSaidasAtivasCentavos").value(75000))
                .andExpect(jsonPath("$.saldoEfetivoCentavos").value(225000))
                .andExpect(jsonPath("$.entradasPrevistasPendentesCentavos").value(120000))
                .andExpect(jsonPath("$.saidasPrevistasPendentesCentavos").value(40000))
                .andExpect(jsonPath("$.saldoPrevistoPendenteCentavos").value(80000))
                .andExpect(jsonPath("$.saldoProjetadoCentavos").value(305000))
                .andExpect(jsonPath("$.possuiMovimentacoesAtivas").value(true))
                .andExpect(jsonPath("$.possuiPrevisoesPendentes").value(true))
                .andExpect(jsonPath("$.comprasAguardandoAprovacao").value(1))
                .andExpect(jsonPath("$.comprasAprovadasAguardandoPagamento").value(1))
                .andExpect(jsonPath("$.gestorFinanceiroAusente").value(false));

        // Perfis sem permissão financeira (incluindo Gestor comum, Líder, Membro e Orientador) recebem 403.
        for (String apelido : List.of("gestorcomum", "liderchassi", "membro-chassi", "orientador")) {
            mvc.perform(get("/api/financeiro/resumo").session(login(apelido)))
                    .andExpect(status().isForbidden());
        }
    }

    private long criarFornecedor(String nome) {
        return jdbc.queryForObject(
                "INSERT INTO fornecedores (nome, ativo) VALUES (?, true) RETURNING id",
                Long.class, nome);
    }

    private long criarSolicitacaoEnviada(MockHttpSession sessao, String titulo, long valorBase) throws Exception {
        String resp = mvc.perform(json(post("/api/financeiro/solicitacoes"), """
                {"titulo":"%s","escopo":"SUBSISTEMAS","subsistemaIds":[%d],
                 "itens":[{"descricao":"Item %s","quantidade":2,"unidade":"un"}]}
                """.formatted(titulo, chassi, titulo)).session(sessao))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long solId = ((Number) JsonPath.read(resp, "$.id")).longValue();
        long itemId = ((Number) JsonPath.read(resp, "$.itens[0].id")).longValue();
        addOrc(sessao, solId, f1, valorBase, itemId);
        addOrc(sessao, solId, f2, valorBase + 2000, itemId);
        addOrc(sessao, solId, f3, valorBase + 5000, itemId);
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/envio", solId), "{}").session(sessao))
                .andExpect(status().isOk());
        return solId;
    }

    private void addOrc(MockHttpSession sessao, long solId, long fornId, long valor, long itemId) throws Exception {
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/orcamentos", solId), """
                {"fornecedorId":%d,"linkOrcamento":"https://forn.test/%d","valorTotalCentavos":%d,"moeda":"BRL","itemIds":[%d]}
                """.formatted(fornId, fornId, valor, itemId)).session(sessao))
                .andExpect(status().isCreated());
    }
}
