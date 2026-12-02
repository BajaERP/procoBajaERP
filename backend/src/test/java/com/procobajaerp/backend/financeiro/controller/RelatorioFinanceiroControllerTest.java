package com.procobajaerp.backend.financeiro.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.JsonPath;
import com.procobajaerp.backend.TesteDeIntegracao;
import com.procobajaerp.backend.equipe.domain.Perfil;

/** Resumo de saldo efetivo vs Previsão e deduplicação de Compra compartilhada em gastos (#170). */
class RelatorioFinanceiroControllerTest extends TesteDeIntegracao {

    private long capitao;
    private long gestorFin;
    private long chassi;
    private long suspensao;
    private long catEntrada;
    private long catSaida;
    private long f1;
    private long f2;
    private long f3;

    @BeforeEach
    void cenarioBase() {
        capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        gestorFin = usuario("gestorfin", Perfil.GESTOR, null);
        gestorFinanceiro(gestorFin, capitao);

        chassi = subsistemaComLider("Chassi", "liderchassi");
        suspensao = subsistemaComLider("Suspensão", "lidersuspensao");
        usuario("gestorcomum", Perfil.GESTOR, chassi);
        usuario("membro-chassi", Perfil.MEMBRO, chassi);
        usuario("orientador", Perfil.ORIENTADOR, null);

        catEntrada = jdbc.queryForObject("""
                INSERT INTO categorias_financeiras (nome, tipo, ativo)
                VALUES ('Patrocínio / Reembolso', 'ENTRADA'::tipo_movimentacao, true)
                RETURNING id""", Long.class);
        catSaida = jdbc.queryForObject("""
                INSERT INTO categorias_financeiras (nome, tipo, ativo)
                VALUES ('Materiais e taxas', 'SAIDA'::tipo_movimentacao, true)
                RETURNING id""", Long.class);

        f1 = criarFornecedor("Fornecedor A");
        f2 = criarFornecedor("Fornecedor B");
        f3 = criarFornecedor("Fornecedor C");
    }

    @Test
    void separaSaldoEfetivoDePrevisoesEDeduplicaCompraCompartilhadaComAutorizacaoEstrita() throws Exception {
        // Estado vazio inicial distingue zero de ausência de dados.
        mvc.perform(get("/api/financeiro/resumo").session(login("gestorfin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldoEfetivoCentavos").value(0))
                .andExpect(jsonPath("$.saldoPrevistoPendenteCentavos").value(0))
                .andExpect(jsonPath("$.possuiMovimentacoesAtivas").value(false))
                .andExpect(jsonPath("$.possuiPrevisoesPendentes").value(false))
                .andExpect(jsonPath("$.gestorFinanceiroAusente").value(false));

        // 1) Entrada avulsa ativa (450000) + Entrada cancelada (999999 ignorada).
        mvc.perform(json(post("/api/financeiro/movimentacoes"), """
                {"tipo":"ENTRADA","categoriaId":%d,"valorCentavos":450000,"dataMovimentacao":"2026-12-01","descricao":"Cota patrocínio"}
                """.formatted(catEntrada)).session(login("capitao")))
                .andExpect(status().isCreated());
        String movCanceladaResp = mvc.perform(json(post("/api/financeiro/movimentacoes"), """
                {"tipo":"ENTRADA","categoriaId":%d,"valorCentavos":999999,"dataMovimentacao":"2026-12-01","descricao":"Erro lançamento"}
                """.formatted(catEntrada)).session(login("capitao")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long movCanceladaId = ((Number) JsonPath.read(movCanceladaResp, "$.id")).longValue();
        mvc.perform(json(post("/api/financeiro/movimentacoes/{id}/cancelamento", movCanceladaId), """
                {"motivo":"Ignorar do saldo"}
                """).session(login("capitao")))
                .andExpect(status().isOk());

        // 2) Saída avulsa geral (20000) em 2026-12-03.
        mvc.perform(json(post("/api/financeiro/movimentacoes"), """
                {"tipo":"SAIDA","categoriaId":%d,"valorCentavos":20000,"dataMovimentacao":"2026-12-03","descricao":"Taxa bancária"}
                """.formatted(catSaida)).session(login("gestorfin")))
                .andExpect(status().isCreated());

        // 3) Previsões: 1 Entrada PENDENTE (100000), 1 Saída PENDENTE (250000), 1 Saída CANCELADA (80000 ignorada).
        mvc.perform(json(post("/api/financeiro/previsoes"), """
                {"tipo":"ENTRADA","categoriaId":%d,"valorEstimadoCentavos":100000,"dataPrevista":"2026-12-20","descricao":"Próxima parcela"}
                """.formatted(catEntrada)).session(login("gestorfin")))
                .andExpect(status().isCreated());
        mvc.perform(json(post("/api/financeiro/previsoes"), """
                {"tipo":"SAIDA","categoriaId":%d,"valorEstimadoCentavos":250000,"dataPrevista":"2026-12-22","descricao":"Inscrição etapa"}
                """.formatted(catSaida)).session(login("gestorfin")))
                .andExpect(status().isCreated());
        String prevCanc = mvc.perform(json(post("/api/financeiro/previsoes"), """
                {"tipo":"SAIDA","categoriaId":%d,"valorEstimadoCentavos":80000,"dataPrevista":"2026-12-23","descricao":"Previsão cancelada"}
                """.formatted(catSaida)).session(login("capitao")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        mvc.perform(json(post("/api/financeiro/previsoes/{id}/cancelamento", ((Number) JsonPath.read(prevCanc, "$.id")).longValue()), """
                {"motivo":"Descartada"}
                """).session(login("capitao")))
                .andExpect(status().isOk());

        // 4) Compra compartilhada (Chassi + Suspensão): aprovada em 60000, Previsão vinculada REALIZADA ao pagar 60000, reembolsada em 10000 -> líquido 50000.
        long compraId = criarEAprovarCompraCompartilhada(60000);
        mvc.perform(json(put("/api/financeiro/compras/{id}/previsao-pagamento", compraId), """
                {"dataPrevistaPagamento":"2026-12-03","categoriaId":%d}
                """.formatted(catSaida)).session(login("gestorfin")))
                .andExpect(status().isOk());
        mvc.perform(json(post("/api/financeiro/compras/{id}/pagamento", compraId), """
                {"dataPagamento":"2026-12-03","valorEfetivoCentavos":60000,"referenciaPagamento":"PIX-COMP","categoriaId":%d}
                """.formatted(catSaida)).session(login("gestorfin")))
                .andExpect(status().isOk());
        mvc.perform(json(post("/api/financeiro/compras/{id}/reembolsos", compraId), """
                {"dataMovimentacao":"2026-12-04","valorCentavos":10000,"categoriaId":%d,"descricao":"Devolução tubo extra"}
                """.formatted(catEntrada)).session(login("gestorfin")))
                .andExpect(status().isCreated());

        // Resumo de caixa:
        // Entradas ativas: 450000 + 10000 = 460000; Saídas ativas: 20000 + 60000 = 80000 -> Saldo efetivo = 380000.
        // Previsões pendentes (Previsão da compra virou REALIZADA, não entra): 100000 - 250000 = -150000 -> Projetado = 230000.
        mvc.perform(get("/api/financeiro/resumo").session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEntradasAtivasCentavos").value(460000))
                .andExpect(jsonPath("$.totalSaidasAtivasCentavos").value(80000))
                .andExpect(jsonPath("$.saldoEfetivoCentavos").value(380000))
                .andExpect(jsonPath("$.entradasPrevistasPendentesCentavos").value(100000))
                .andExpect(jsonPath("$.saidasPrevistasPendentesCentavos").value(250000))
                .andExpect(jsonPath("$.saldoPrevistoPendenteCentavos").value(-150000))
                .andExpect(jsonPath("$.saldoProjetadoCentavos").value(230000))
                .andExpect(jsonPath("$.possuiMovimentacoesAtivas").value(true))
                .andExpect(jsonPath("$.possuiPrevisoesPendentes").value(true));

        // Relatório de gastos: Chassi = 50000, Suspensão = 50000 (integral em ambos), totalComprasEquipe = 50000 (1x!), gastosGerais = 20000, totalEquipe = 70000.
        mvc.perform(get("/api/financeiro/relatorios/gastos?inicio=2026-12-01&fim=2026-12-31")
                        .session(login("gestorfin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.possuiDados").value(true))
                .andExpect(jsonPath("$.totalComprasEquipeCentavos").value(50000))
                .andExpect(jsonPath("$.gastosGeraisCentavos").value(20000))
                .andExpect(jsonPath("$.totalEquipeCentavos").value(70000))
                .andExpect(jsonPath("$.porSubsistema", hasSize(2)))
                .andExpect(jsonPath("$.porSubsistema[0].subsistema.nome").value("Chassi"))
                .andExpect(jsonPath("$.porSubsistema[0].totalCentavos").value(50000))
                .andExpect(jsonPath("$.porSubsistema[0].contemCompartilhadas").value(true))
                .andExpect(jsonPath("$.porSubsistema[1].subsistema.nome").value("Suspensão"))
                .andExpect(jsonPath("$.porSubsistema[1].totalCentavos").value(50000))
                .andExpect(jsonPath("$.porSubsistema[1].contemCompartilhadas").value(true))
                .andExpect(jsonPath("$.itens", hasSize(2)));

        // Filtro por Subsistema retorna apenas a compra do Subsistema filtrado (sem gasto geral avulso).
        mvc.perform(get("/api/financeiro/relatorios/gastos?subsistemaId=" + chassi).session(login("gestorfin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.porSubsistema", hasSize(1)))
                .andExpect(jsonPath("$.totalEquipeCentavos").value(50000))
                .andExpect(jsonPath("$.itens", hasSize(1)));

        // Autorização estrita: perfis não financeiros (e ex-Gestor Financeiro após perder vínculo) recebem 403.
        for (String apelido : List.of("gestorcomum", "liderchassi", "membro-chassi", "orientador")) {
            mvc.perform(get("/api/financeiro/resumo").session(login(apelido))).andExpect(status().isForbidden());
            mvc.perform(get("/api/financeiro/relatorios/gastos").session(login(apelido))).andExpect(status().isForbidden());
        }
        jdbc.update("UPDATE usuarios SET subsistema_id = ? WHERE id = ?", suspensao, gestorFin);
        mvc.perform(get("/api/financeiro/resumo").session(login("gestorfin"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/financeiro/relatorios/gastos").session(login("gestorfin"))).andExpect(status().isForbidden());
    }

    private long criarFornecedor(String nome) {
        return jdbc.queryForObject(
                "INSERT INTO fornecedores (nome, ativo) VALUES (?, true) RETURNING id",
                Long.class, nome);
    }

    private long criarEAprovarCompraCompartilhada(long valor) throws Exception {
        String resp = mvc.perform(json(post("/api/financeiro/solicitacoes"), """
                {"titulo":"Tubos SAE 1020","escopo":"SUBSISTEMAS","subsistemaIds":[%d,%d],
                 "itens":[{"descricao":"Tubo 25mm","quantidade":6,"unidade":"m"}]}
                """.formatted(chassi, suspensao)).session(login("capitao")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long solId = ((Number) JsonPath.read(resp, "$.id")).longValue();
        long itemId = ((Number) JsonPath.read(resp, "$.itens[0].id")).longValue();
        long orc1 = addOrc(solId, f1, valor, itemId);
        addOrc(solId, f2, valor + 5000, itemId);
        addOrc(solId, f3, valor + 9000, itemId);
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/envio", solId), "{}").session(login("capitao")))
                .andExpect(status().isOk());
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/decisoes", solId), """
                {"decisao":"APROVADA","orcamentoId":%d}
                """.formatted(orc1)).session(login("capitao")))
                .andExpect(status().isOk());
        String aprovada = mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/decisoes", solId), """
                {"decisao":"APROVADA","orcamentoId":%d}
                """.formatted(orc1)).session(login("gestorfin")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(aprovada, "$.compra.id")).longValue();
    }

    private long addOrc(long solId, long fornId, long valor, long itemId) throws Exception {
        String resp = mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/orcamentos", solId), """
                {"fornecedorId":%d,"linkOrcamento":"https://forn.test/%d","valorTotalCentavos":%d,"moeda":"BRL","itemIds":[%d]}
                """.formatted(fornId, fornId, valor, itemId)).session(login("capitao")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(resp, "$.orcamentos[*].id");
        return ids.get(ids.size() - 1).longValue();
    }
}
