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

/** Correção de Saída indevida e registro de Reembolsos com limite pago (#159). */
class CorrecaoReembolsoControllerTest extends TesteDeIntegracao {

    private long capitao;
    private long gestorFin;
    private long chassi;
    private long eventoId;
    private long catSaida;
    private long catEntrada;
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
        catEntrada = jdbc.queryForObject("""
                INSERT INTO categorias_financeiras (nome, tipo, ativo)
                VALUES ('Estornos e reembolsos', 'ENTRADA'::tipo_movimentacao, true)
                RETURNING id""", Long.class);

        f1 = criarFornecedor("ProRace Componentes");
        f2 = criarFornecedor("MetalFreios Sul");
        f3 = criarFornecedor("AutoBaja Parts");
    }

    @Test
    void corrigeSaidaIndevidaReabrindoPrevisaoEPermiteNovoPagamento() throws Exception {
        CenaCompra cena = criarEAprovarCompra(71500);

        // Cria Previsão vinculada e registra Pagamento indevido.
        mvc.perform(json(put("/api/financeiro/compras/{id}/previsao-pagamento", cena.compraId()), """
                {"dataPrevistaPagamento":"2026-12-03","categoriaId":%d}
                """.formatted(catSaida)).session(login("gestorfin")))
                .andExpect(status().isOk());

        String pagoResp = mvc.perform(json(post("/api/financeiro/compras/{id}/pagamento", cena.compraId()), """
                {"dataPagamento":"2026-12-02","valorEfetivoCentavos":71500,"referenciaPagamento":"PIX-ERRADO","categoriaId":%d}
                """.formatted(catSaida)).session(login("gestorfin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.previsaoVinculada.situacao").value("REALIZADA"))
                .andReturn().getResponse().getContentAsString();
        long movErradaId = ((Number) JsonPath.read(pagoResp, "$.pagamentoAtivo.id")).longValue();

        // Perfis não financeiros recebem 403.
        for (String apelido : List.of("gestorcomum", "liderchassi", "membro-chassi", "orientador")) {
            mvc.perform(json(post("/api/financeiro/compras/{id}/pagamento/cancelamento", cena.compraId()), """
                    {"motivo":"Sem permissão"}
                    """).session(login(apelido)))
                    .andExpect(status().isForbidden());
        }

        // Cancela Pagamento indevido -> Saída fica CANCELADA no histórico, Previsão volta para PENDENTE, Compra volta para APROVADA.
        mvc.perform(json(post("/api/financeiro/compras/{id}/pagamento/cancelamento", cena.compraId()), """
                {"motivo":"Lançado na conta errada"}
                """).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusSolicitacao").value("APROVADA"))
                .andExpect(jsonPath("$.realizadaEm").value(nullValue()))
                .andExpect(jsonPath("$.referenciaPagamento").value(nullValue()))
                .andExpect(jsonPath("$.pagamentoAtivo").value(nullValue()))
                .andExpect(jsonPath("$.previsaoVinculada.situacao").value("PENDENTE"))
                .andExpect(jsonPath("$.previsaoVinculada.movimentacaoEfetivaId").value(nullValue()))
                .andExpect(jsonPath("$.capacidades.podeRegistrarPagamento").value(true));

        // Movimentação indevida preservada no histórico como CANCELADA.
        mvc.perform(get("/api/financeiro/movimentacoes/{id}", movErradaId).session(login("gestorfin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("CANCELADA"))
                .andExpect(jsonPath("$.justificativaCancelamento").value("Lançado na conta errada"));

        // Registra o novo Pagamento correto e verifica que a mesma Previsão volta para REALIZADA com o novo lançamento.
        mvc.perform(json(post("/api/financeiro/compras/{id}/pagamento", cena.compraId()), """
                {"dataPagamento":"2026-12-03","valorEfetivoCentavos":70000,"referenciaPagamento":"PIX-CERTO",
                 "categoriaId":%d,"observacao":"Desconto aplicado na nova emissão"}
                """.formatted(catSaida)).session(login("gestorfin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusSolicitacao").value("REALIZADA_PAGA"))
                .andExpect(jsonPath("$.pagamentoAtivo.valorCentavos").value(70000))
                .andExpect(jsonPath("$.previsaoVinculada.situacao").value("REALIZADA"))
                .andExpect(jsonPath("$.previsaoVinculada.movimentacaoEfetivaId").value(notNullValue()));

        mvc.perform(get("/api/financeiro/solicitacoes/{id}/historico", cena.solicitacaoId()).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.historicoStatus", hasSize(6)))
                .andExpect(jsonPath("$.historicoStatus[1].statusNovo").value("APROVADA"))
                .andExpect(jsonPath("$.historicoStatus[1].motivo").value("Lançado na conta errada"));
    }

    @Test
    void registraReembolsosParciaisBloqueiaExcedenteInclusiveConcorrenteEImpedeEstornoComReembolsoAtivo()
            throws Exception {
        CenaCompra cena = criarEAprovarCompra(71500);
        mvc.perform(json(post("/api/financeiro/compras/{id}/pagamento", cena.compraId()), """
                {"dataPagamento":"2026-12-02","valorEfetivoCentavos":70000,"referenciaPagamento":"PIX-9914",
                 "categoriaId":%d,"observacao":"Desconto à vista"}
                """.formatted(catSaida)).session(login("gestorfin")))
                .andExpect(status().isOk());

        // Categoria incompatível (SAIDA) em reembolso falha com 422.
        mvc.perform(json(post("/api/financeiro/compras/{id}/reembolsos", cena.compraId()), """
                {"dataMovimentacao":"2026-12-04","valorCentavos":2000,"categoriaId":%d,"descricao":"Tipo errado"}
                """.formatted(catSaida)).session(login("gestorfin")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("CATEGORIA_INCOMPATIVEL"));

        // Primeiro reembolso parcial válido: R$ 20,00 (2000), restando 68000 disponíveis.
        String r1Resp = mvc.perform(json(post("/api/financeiro/compras/{id}/reembolsos", cena.compraId()), """
                {"dataMovimentacao":"2026-12-04","valorCentavos":2000,"categoriaId":%d,
                 "descricao":"Devolução parcial de frete"}
                """.formatted(catEntrada)).session(login("gestorfin")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reembolsos", hasSize(1)))
                .andExpect(jsonPath("$.reembolsos[0].origem").value("REEMBOLSO_COMPRA"))
                .andExpect(jsonPath("$.reembolsos[0].evento.id").value((int) eventoId))
                .andExpect(jsonPath("$.totalReembolsadoCentavos").value(2000))
                .andExpect(jsonPath("$.saldoReembolsavelCentavos").value(68000))
                .andExpect(jsonPath("$.custoLiquidoCentavos").value(68000))
                .andExpect(jsonPath("$.pagamentoAtivo.valorCentavos").value(70000))
                .andReturn().getResponse().getContentAsString();
        long reemb1Id = ((Number) JsonPath.read(r1Resp, "$.reembolsos[0].id")).longValue();

        // Excedente (70000 > 68000 disponíveis) -> 422 REEMBOLSO_EXCEDE_VALOR_PAGO sem gravar nada.
        mvc.perform(json(post("/api/financeiro/compras/{id}/reembolsos", cena.compraId()), """
                {"dataMovimentacao":"2026-12-05","valorCentavos":70000,"categoriaId":%d,"descricao":"Excedente"}
                """.formatted(catEntrada)).session(login("capitao")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("REEMBOLSO_EXCEDE_VALOR_PAGO"))
                .andExpect(jsonPath("$.limiteDisponivelCentavos").value(68000));

        // Tentar corrigir pagamento com reembolso ativo é recusado com 409 REEMBOLSO_ATIVO_EXISTENTE.
        mvc.perform(json(post("/api/financeiro/compras/{id}/pagamento/cancelamento", cena.compraId()), """
                {"motivo":"Tentativa com reembolso ativo"}
                """).session(login("capitao")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("REEMBOLSO_ATIVO_EXISTENTE"));

        // Concorrência em 2 threads tentando reembolsar 50000 cada quando restam 68000: 1 cria (201) e 1 falha (422).
        MockHttpSession sessaoCap = login("capitao");
        MockHttpSession sessaoFin = login("gestorfin");
        CountDownLatch pronto = new CountDownLatch(2);
        CountDownLatch dispara = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> fA = pool.submit(() -> {
                pronto.countDown();
                dispara.await();
                return mvc.perform(json(post("/api/financeiro/compras/{id}/reembolsos", cena.compraId()), """
                        {"dataMovimentacao":"2026-12-06","valorCentavos":50000,"categoriaId":%d,"descricao":"Devolucao A"}
                        """.formatted(catEntrada)).session(sessaoCap))
                        .andReturn().getResponse().getStatus();
            });
            Future<Integer> fB = pool.submit(() -> {
                pronto.countDown();
                dispara.await();
                return mvc.perform(json(post("/api/financeiro/compras/{id}/reembolsos", cena.compraId()), """
                        {"dataMovimentacao":"2026-12-06","valorCentavos":50000,"categoriaId":%d,"descricao":"Devolucao B"}
                        """.formatted(catEntrada)).session(sessaoFin))
                        .andReturn().getResponse().getStatus();
            });
            pronto.await();
            dispara.countDown();
            assertThat(List.of(fA.get(), fB.get())).containsExactlyInAnyOrder(201, 422);
        } finally {
            pool.shutdownNow();
        }

        mvc.perform(get("/api/financeiro/compras/{id}", cena.compraId()).session(login("gestorfin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalReembolsadoCentavos").value(52000))
                .andExpect(jsonPath("$.saldoReembolsavelCentavos").value(18000))
                .andExpect(jsonPath("$.custoLiquidoCentavos").value(18000));

        // Cancela ambos os reembolsos via /movimentacoes/{id}/cancelamento -> libera correção do pagamento.
        String detalhe = mvc.perform(get("/api/financeiro/compras/{id}", cena.compraId()).session(login("gestorfin")))
                .andReturn().getResponse().getContentAsString();
        List<Integer> todosReembs = JsonPath.read(detalhe, "$.reembolsos[*].id");
        assertThat(todosReembs).contains((int) reemb1Id).hasSize(2);
        for (Integer rId : todosReembs) {
            mvc.perform(json(post("/api/financeiro/movimentacoes/{id}/cancelamento", rId), """
                    {"motivo":"Estornando reembolso para corrigir saída"}
                    """).session(login("gestorfin")))
                    .andExpect(status().isOk());
        }

        mvc.perform(json(post("/api/financeiro/compras/{id}/pagamento/cancelamento", cena.compraId()), """
                {"motivo":"Agora sem reembolsos ativos"}
                """).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusSolicitacao").value("APROVADA"));
    }

    private long criarFornecedor(String nome) {
        return jdbc.queryForObject(
                "INSERT INTO fornecedores (nome, ativo) VALUES (?, true) RETURNING id",
                Long.class, nome);
    }

    private CenaCompra criarEAprovarCompra(long valorOrc1) throws Exception {
        String resp = mvc.perform(json(post("/api/financeiro/solicitacoes"), """
                {"titulo":"Conjunto de pastilhas","escopo":"SUBSISTEMAS","subsistemaIds":[%d],"eventoId":%d,
                 "itens":[{"descricao":"Pastilha","quantidade":2,"unidade":"un"}]}
                """.formatted(chassi, eventoId)).session(login("membro-chassi")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long solId = ((Number) JsonPath.read(resp, "$.id")).longValue();
        long itemId = ((Number) JsonPath.read(resp, "$.itens[0].id")).longValue();
        long orc1 = addOrc(solId, f1, valorOrc1, itemId);
        addOrc(solId, f2, valorOrc1 + 2000, itemId);
        addOrc(solId, f3, valorOrc1 + 4000, itemId);
        mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/envio", solId), "{}").session(login("membro-chassi")))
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
        return new CenaCompra(solId, compraId);
    }

    private long addOrc(long solId, long fornId, long valor, long itemId) throws Exception {
        String resp = mvc.perform(json(post("/api/financeiro/solicitacoes/{id}/orcamentos", solId), """
                {"fornecedorId":%d,"linkOrcamento":"https://forn.test/%d","valorTotalCentavos":%d,"moeda":"BRL","itemIds":[%d]}
                """.formatted(fornId, fornId, valor, itemId)).session(login("membro-chassi")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(resp, "$.orcamentos[*].id");
        return ids.get(ids.size() - 1).longValue();
    }

    private record CenaCompra(long solicitacaoId, long compraId) {
    }
}
