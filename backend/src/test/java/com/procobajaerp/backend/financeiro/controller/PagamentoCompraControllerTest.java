package com.procobajaerp.backend.financeiro.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import com.jayway.jsonpath.JsonPath;
import com.procobajaerp.backend.TesteDeIntegracao;
import com.procobajaerp.backend.equipe.domain.Perfil;

/** Previsão vinculada à Compra, cancelamento antes de pagar e Pagamento atômico (#142). */
class PagamentoCompraControllerTest extends TesteDeIntegracao {

    private long capitao;
    private long gestorFin;
    private long chassi;
    private long eventoId;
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
        usuario("gestorcomum", Perfil.GESTOR, chassi);
        usuario("membro-chassi", Perfil.MEMBRO, chassi);
        usuario("orientador", Perfil.ORIENTADOR, null);

        eventoId = jdbc.queryForObject("""
                INSERT INTO eventos (tipo, nome, inicio_em, criado_por_usuario_id)
                VALUES ('COMPETICAO'::tipo_evento, 'Baja Sul 2026', now(), ?)
                RETURNING id""", Long.class, capitao);
        catSaida = jdbc.queryForObject("""
                INSERT INTO categorias_financeiras (nome, tipo, ativo)
                VALUES ('Materiais e peças', 'SAIDA'::tipo_movimentacao, true)
                RETURNING id""", Long.class);

        f1 = criarFornecedor("Fornecedor A");
        f2 = criarFornecedor("Fornecedor B");
        f3 = criarFornecedor("Fornecedor C");
    }

    @Test
    void definePrevisaoValidaAumentoDescontoTrocaFornecedorERegistraPagamentoAtomico() throws Exception {
        CenaAprovada cena = criarEAprovarCompra("membro-chassi", 71500);

        // Perfis sem acesso financeiro recebem 403.
        for (String apelido : List.of("gestorcomum", "liderchassi", "membro-chassi", "orientador")) {
            mvc.perform(get("/api/financeiro/compras").session(login(apelido)))
                    .andExpect(status().isForbidden());
            mvc.perform(get("/api/financeiro/compras/{id}", cena.compraId()).session(login(apelido)))
                    .andExpect(status().isForbidden());
        }

        // Define Previsão vinculada e atualiza em seguida (mantém única Previsão pendente por ux_previsao_compra_nao_cancelada).
        mvc.perform(json(put("/api/financeiro/compras/{id}/previsao-pagamento", cena.compraId()), """
                {"dataPrevistaPagamento":"2026-12-03","categoriaId":%d,"observacoes":"Agendado"}
                """.formatted(catSaida)).session(login("gestorfin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dataPrevistaPagamento").value("2026-12-03"))
                .andExpect(jsonPath("$.previsaoVinculada.situacao").value("PENDENTE"))
                .andExpect(jsonPath("$.previsaoVinculada.valorEstimadoCentavos").value(71500));

        mvc.perform(json(put("/api/financeiro/compras/{id}/previsao-pagamento", cena.compraId()), """
                {"dataPrevistaPagamento":"2026-12-04","categoriaId":%d}
                """.formatted(catSaida)).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.previsaoVinculada.dataPrevista").value("2026-12-04"));

        // Aumento por frete (74000 > 71500) -> 422 EXIGE_NOVA_REVISAO.
        mvc.perform(json(post("/api/financeiro/compras/{id}/pagamento", cena.compraId()), """
                {"dataPagamento":"2026-12-02","valorEfetivoCentavos":74000,"referenciaPagamento":"PIX-001","categoriaId":%d}
                """.formatted(catSaida)).session(login("gestorfin")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("EXIGE_NOVA_REVISAO"))
                .andExpect(jsonPath("$.valorAprovadoCentavos").value(71500))
                .andExpect(jsonPath("$.valorInformadoCentavos").value(74000));

        // Troca de Fornecedor -> 422 EXIGE_NOVA_REVISAO.
        mvc.perform(json(post("/api/financeiro/compras/{id}/pagamento", cena.compraId()), """
                {"dataPagamento":"2026-12-02","valorEfetivoCentavos":71500,"referenciaPagamento":"PIX-001",
                 "categoriaId":%d,"fornecedorId":%d}
                """.formatted(catSaida, f2)).session(login("gestorfin")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("EXIGE_NOVA_REVISAO"));

        // Desconto sem observação -> 422 OBSERVACAO_OBRIGATORIA_DESCONTO.
        mvc.perform(json(post("/api/financeiro/compras/{id}/pagamento", cena.compraId()), """
                {"dataPagamento":"2026-12-02","valorEfetivoCentavos":70000,"referenciaPagamento":"PIX-001","categoriaId":%d}
                """.formatted(catSaida)).session(login("gestorfin")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("OBSERVACAO_OBRIGATORIA_DESCONTO"));

        // Pagamento com desconto e observação -> REALIZADA_PAGA, Saída ativa herdando Evento e Previsão REALIZADA.
        mvc.perform(json(post("/api/financeiro/compras/{id}/pagamento", cena.compraId()), """
                {"dataPagamento":"2026-12-02","valorEfetivoCentavos":70000,"referenciaPagamento":"PIX-20261202-9914",
                 "categoriaId":%d,"fornecedorId":%d,"observacao":"Desconto negociado no pagamento à vista."}
                """.formatted(catSaida, f1)).session(login("gestorfin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusSolicitacao").value("REALIZADA_PAGA"))
                .andExpect(jsonPath("$.realizadaEm").value(notNullValue()))
                .andExpect(jsonPath("$.referenciaPagamento").value("PIX-20261202-9914"))
                .andExpect(jsonPath("$.pagamentoAtivo.tipo").value("SAIDA"))
                .andExpect(jsonPath("$.pagamentoAtivo.origem").value("PAGAMENTO_COMPRA"))
                .andExpect(jsonPath("$.pagamentoAtivo.valorCentavos").value(70000))
                .andExpect(jsonPath("$.pagamentoAtivo.evento.id").value((int) eventoId))
                .andExpect(jsonPath("$.previsaoVinculada.situacao").value("REALIZADA"))
                .andExpect(jsonPath("$.previsaoVinculada.movimentacaoEfetivaId").value(notNullValue()))
                .andExpect(jsonPath("$.custoLiquidoCentavos").value(70000));

        // Segundo pagamento repetido falha com 409.
        mvc.perform(json(post("/api/financeiro/compras/{id}/pagamento", cena.compraId()), """
                {"dataPagamento":"2026-12-02","valorEfetivoCentavos":70000,"referenciaPagamento":"PIX-DUP","categoriaId":%d}
                """.formatted(catSaida)).session(login("capitao")))
                .andExpect(status().isConflict());

        // Sigilo RF32: Solicitante não vê mais valores nem previsão após pagamento; Gestor Financeiro continua vendo.
        mvc.perform(get("/api/financeiro/solicitacoes/{id}", cena.solicitacaoId()).session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REALIZADA_PAGA"))
                .andExpect(jsonPath("$.valoresAutorizados").value(false))
                .andExpect(jsonPath("$.compra.valorEfetivoPagoCentavos").value(nullValue()))
                .andExpect(jsonPath("$.compra.previsaoVinculada").value(nullValue()));

        mvc.perform(get("/api/financeiro/solicitacoes/{id}", cena.solicitacaoId()).session(login("gestorfin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valoresAutorizados").value(true))
                .andExpect(jsonPath("$.compra.valorEfetivoPagoCentavos").value(70000))
                .andExpect(jsonPath("$.compra.previsaoVinculada.situacao").value("REALIZADA"));
    }

    @Test
    void bloqueiaPagamentoConcorrenteCancelaAntesDePagarESuspendeNaReabertura() throws Exception {
        // 1) Pagamento concorrente em 2 threads: apenas 1 vence (200) e a outra recebe 409.
        CenaAprovada concorrente = criarEAprovarCompra("capitao", 50000);
        MockHttpSession sessaoCap = login("capitao");
        MockHttpSession sessaoFin = login("gestorfin");
        CountDownLatch pronto = new CountDownLatch(2);
        CountDownLatch dispara = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> r1 = pool.submit(() -> {
                pronto.countDown();
                dispara.await();
                return mvc.perform(json(post("/api/financeiro/compras/{id}/pagamento", concorrente.compraId()), """
                        {"dataPagamento":"2026-12-02","valorEfetivoCentavos":50000,"referenciaPagamento":"PIX-T1","categoriaId":%d}
                        """.formatted(catSaida)).session(sessaoCap))
                        .andReturn().getResponse().getStatus();
            });
            Future<Integer> r2 = pool.submit(() -> {
                pronto.countDown();
                dispara.await();
                return mvc.perform(json(post("/api/financeiro/compras/{id}/pagamento", concorrente.compraId()), """
                        {"dataPagamento":"2026-12-02","valorEfetivoCentavos":50000,"referenciaPagamento":"PIX-T2","categoriaId":%d}
                        """.formatted(catSaida)).session(sessaoFin))
                        .andReturn().getResponse().getStatus();
            });
            pronto.await();
            dispara.countDown();
            List<Integer> statusCodes = List.of(r1.get(), r2.get());
            assertThat(statusCodes).containsExactlyInAnyOrder(200, 409);
        } finally {
            pool.shutdownNow();
        }
        Integer saidasAtivas = jdbc.queryForObject(
                "SELECT count(*) FROM movimentacoes_financeiras WHERE compra_id = ? AND situacao = 'ATIVA'",
                Integer.class, concorrente.compraId());
        assertThat(saidasAtivas).isEqualTo(1);

        // 2) Cancelamento de Compra aprovada antes do pagamento cancela Previsão vinculada PENDENTE.
        CenaAprovada paraCancelar = criarEAprovarCompra("capitao", 30000);
        mvc.perform(json(put("/api/financeiro/compras/{id}/previsao-pagamento", paraCancelar.compraId()), """
                {"dataPrevistaPagamento":"2026-12-10","categoriaId":%d}
                """.formatted(catSaida)).session(login("gestorfin")))
                .andExpect(status().isOk());

        mvc.perform(json(post("/api/financeiro/compras/{id}/cancelamento", paraCancelar.compraId()), """
                {"motivo":"Fornecedor desistiu da venda antes do pagamento"}
                """).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusSolicitacao").value("CANCELADA"))
                .andExpect(jsonPath("$.previsaoVinculada").value(nullValue()));

        String situacaoPrev = jdbc.queryForObject(
                "SELECT situacao::text FROM previsoes_financeiras WHERE compra_id = ?",
                String.class, paraCancelar.compraId());
        assertThat(situacaoPrev).isEqualTo("CANCELADA");

        // 3) Reabertura por nova Revisão cancela Previsão pendente e suspende Compra até reaprovação.
        CenaAprovada reaberta = criarEAprovarCompra("capitao", 40000);
        mvc.perform(json(put("/api/financeiro/compras/{id}/previsao-pagamento", reaberta.compraId()), """
                {"dataPrevistaPagamento":"2026-12-12","categoriaId":%d}
                """.formatted(catSaida)).session(login("gestorfin")))
                .andExpect(status().isOk());

        String rev2Resp = mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/nova-revisao", reaberta.solicitacaoId()), """
                {"motivo":"Frete subiu para R$ 450,00"}
                """).session(login("gestorfin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PLANEJADA"))
                .andExpect(jsonPath("$.revisaoAtual").value(2))
                .andReturn().getResponse().getContentAsString();

        // Enquanto suspensa por reabertura, tentativa de pagar retorna 409 COMPRA_SUSPENSA_POR_REABERTURA.
        mvc.perform(json(post("/api/financeiro/compras/{id}/pagamento", reaberta.compraId()), """
                {"dataPagamento":"2026-12-02","valorEfetivoCentavos":40000,"referenciaPagamento":"PIX-SUSP","categoriaId":%d}
                """.formatted(catSaida)).session(login("capitao")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("COMPRA_SUSPENSA_POR_REABERTURA"));

        mvc.perform(get("/api/financeiro/compras/{id}", reaberta.compraId()).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suspensaPorReabertura").value(true))
                .andExpect(jsonPath("$.capacidades.podeRegistrarPagamento").value(false));

        // Atualiza orçamento na Revisão 2 para 45000, envia e reaprova -> libera pagamento no novo valor.
        List<Integer> orcsRev2 = JsonPath.read(rev2Resp, "$.orcamentos[*].id");
        List<Integer> itensRev2 = JsonPath.read(rev2Resp, "$.itens[*].id");
        long orcRev2 = orcsRev2.get(0).longValue();
        long itemRev2 = itensRev2.get(0).longValue();
        mvc.perform(json(put("/api/financeiro/solicitacoes/{id}/orcamentos/{orcId}", reaberta.solicitacaoId(), orcRev2), """
                {"fornecedorId":%d,"linkOrcamento":"https://forn.test/rev2","valorTotalCentavos":45000,"moeda":"BRL","itemIds":[%d]}
                """.formatted(f1, itemRev2)).session(login("gestorfin")))
                .andExpect(status().isOk());
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/envio", reaberta.solicitacaoId()), "{}")
                        .session(login("gestorfin")))
                .andExpect(status().isOk());
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/decisoes", reaberta.solicitacaoId()), """
                {"decisao":"APROVADA","orcamentoId":%d}
                """.formatted(orcRev2)).session(login("capitao")))
                .andExpect(status().isOk());
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/decisoes", reaberta.solicitacaoId()), """
                {"decisao":"APROVADA","orcamentoId":%d}
                """.formatted(orcRev2)).session(login("gestorfin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APROVADA"))
                .andExpect(jsonPath("$.compra.revisaoAprovada").value(2));

        mvc.perform(json(post("/api/financeiro/compras/{id}/pagamento", reaberta.compraId()), """
                {"dataPagamento":"2026-12-03","valorEfetivoCentavos":45000,"referenciaPagamento":"PIX-REV2","categoriaId":%d}
                """.formatted(catSaida)).session(login("gestorfin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusSolicitacao").value("REALIZADA_PAGA"))
                .andExpect(jsonPath("$.suspensaPorReabertura").value(false))
                .andExpect(jsonPath("$.revisaoAprovada").value(2))
                .andExpect(jsonPath("$.pagamentoAtivo.valorCentavos").value(45000));
    }

    private long criarFornecedor(String nome) {
        return jdbc.queryForObject(
                "INSERT INTO fornecedores (nome, ativo) VALUES (?, true) RETURNING id",
                Long.class, nome);
    }

    private CenaAprovada criarEAprovarCompra(String apelidoSolicitante, long valorOrc1) throws Exception {
        String resp = mvc.perform(json(post("/api/financeiro/solicitacoes"), """
                {"titulo":"Jogo de pastilhas e discos","escopo":"SUBSISTEMAS","subsistemaIds":[%d],"eventoId":%d,
                 "itens":[{"descricao":"Pastilha","quantidade":2,"unidade":"un"}]}
                """.formatted(chassi, eventoId)).session(login(apelidoSolicitante)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long solId = ((Number) JsonPath.read(resp, "$.id")).longValue();
        long itemId = ((Number) JsonPath.read(resp, "$.itens[0].id")).longValue();
        long orc1 = addOrc(apelidoSolicitante, solId, f1, valorOrc1, itemId);
        addOrc(apelidoSolicitante, solId, f2, valorOrc1 + 2000, itemId);
        addOrc(apelidoSolicitante, solId, f3, valorOrc1 + 4000, itemId);
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/envio", solId), "{}").session(login(apelidoSolicitante)))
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
        long compraId = ((Number) JsonPath.read(aprovada, "$.compra.id")).longValue();
        return new CenaAprovada(solId, compraId);
    }

    private long addOrc(String apelido, long solId, long fornId, long valor, long itemId) throws Exception {
        String resp = mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/orcamentos", solId), """
                {"fornecedorId":%d,"linkOrcamento":"https://forn.test/%d","valorTotalCentavos":%d,"moeda":"BRL","itemIds":[%d]}
                """.formatted(fornId, fornId, valor, itemId)).session(login(apelido)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(resp, "$.orcamentos[*].id");
        return ids.get(ids.size() - 1).longValue();
    }

    private record CenaAprovada(long solicitacaoId, long compraId) {
    }
}
