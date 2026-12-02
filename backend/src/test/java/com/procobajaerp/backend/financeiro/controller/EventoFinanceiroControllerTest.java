package com.procobajaerp.backend.financeiro.controller;

import static org.hamcrest.Matchers.empty;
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

/** Consulta financeira autorizada por Evento com propagação de eventoId e estado vazio (#161). */
class EventoFinanceiroControllerTest extends TesteDeIntegracao {

    private long capitao;
    private long gestorFin;
    private long chassi;
    private long eventoA;
    private long eventoB;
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
        usuario("gestorcomum", Perfil.GESTOR, chassi);
        usuario("membro-chassi", Perfil.MEMBRO, chassi);
        usuario("orientador", Perfil.ORIENTADOR, null);

        eventoA = jdbc.queryForObject("""
                INSERT INTO eventos (tipo, nome, inicio_em, criado_por_usuario_id)
                VALUES ('COMPETICAO'::tipo_evento, 'Baja Sul 2026', '2026-12-18T08:00:00Z', ?)
                RETURNING id""", Long.class, capitao);
        eventoB = jdbc.queryForObject("""
                INSERT INTO eventos (tipo, nome, inicio_em, criado_por_usuario_id)
                VALUES ('REUNIAO'::tipo_evento, 'Reunião de revisão', '2026-12-05T19:00:00Z', ?)
                RETURNING id""", Long.class, capitao);

        catEntrada = jdbc.queryForObject("""
                INSERT INTO categorias_financeiras (nome, tipo, ativo)
                VALUES ('Estornos / Patrocínio', 'ENTRADA'::tipo_movimentacao, true)
                RETURNING id""", Long.class);
        catSaida = jdbc.queryForObject("""
                INSERT INTO categorias_financeiras (nome, tipo, ativo)
                VALUES ('Inscrições e peças', 'SAIDA'::tipo_movimentacao, true)
                RETURNING id""", Long.class);

        f1 = criarFornecedor("ProRace Componentes");
        f2 = criarFornecedor("Fornecedor B");
        f3 = criarFornecedor("Fornecedor C");
    }

    @Test
    void retornaRegistrosVinculadosPropagandoEventoIdEstadoVazioEAutorizacao() throws Exception {
        // Compra 1 vinculada ao eventoA: aprovada em 71500, paga em 70000 e reembolsada em 2000 -> propaga eventoA para Saída e Reembolso.
        CenaCompra c1 = criarEAprovarCompra("Pastilhas de freio", "SUBSISTEMAS", List.of(chassi), eventoA, 71500);
        mvc.perform(json(post("/api/financeiro/compras/{id}/pagamento", c1.compraId()), """
                {"dataPagamento":"2026-12-02","valorEfetivoCentavos":70000,"referenciaPagamento":"PIX-EVT1",
                 "categoriaId":%d,"observacao":"Desconto"}
                """.formatted(catSaida)).session(login("gestorfin")))
                .andExpect(status().isOk());
        mvc.perform(json(post("/api/financeiro/compras/{id}/reembolsos", c1.compraId()), """
                {"dataMovimentacao":"2026-12-04","valorCentavos":2000,"categoriaId":%d,"descricao":"Devolução frete"}
                """.formatted(catEntrada)).session(login("gestorfin")))
                .andExpect(status().isCreated());

        // Compra 2 vinculada ao eventoA: aprovada em 120000 com Previsão vinculada PENDENTE (herda eventoA).
        CenaCompra c2 = criarEAprovarCompra("Taxa de inscrição", "GERAL", List.of(), eventoA, 120000);
        mvc.perform(json(put("/api/financeiro/compras/{id}/previsao-pagamento", c2.compraId()), """
                {"dataPrevistaPagamento":"2026-12-10","categoriaId":%d}
                """.formatted(catSaida)).session(login("capitao")))
                .andExpect(status().isOk());

        // Consulta Evento A com registros consolidados.
        mvc.perform(get("/api/financeiro/eventos/{eventoId}/registros", eventoA).session(login("gestorfin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.evento.id").value((int) eventoA))
                .andExpect(jsonPath("$.possuiRegistros").value(true))
                .andExpect(jsonPath("$.totais.entradasAtivasCentavos").value(2000))
                .andExpect(jsonPath("$.totais.saidasAtivasCentavos").value(70000))
                .andExpect(jsonPath("$.totais.entradasPrevistasPendentesCentavos").value(0))
                .andExpect(jsonPath("$.totais.saidasPrevistasPendentesCentavos").value(120000))
                .andExpect(jsonPath("$.solicitacoes", hasSize(2)))
                .andExpect(jsonPath("$.compras", hasSize(2)))
                .andExpect(jsonPath("$.movimentacoes", hasSize(2)))
                .andExpect(jsonPath("$.previsoes", hasSize(1)))
                .andExpect(jsonPath("$.previsoes[0].compraId").value((int) c2.compraId()));

        // Consulta Evento B sem vínculos -> estado vazio explícito (possuiRegistros = false).
        mvc.perform(get("/api/financeiro/eventos/{eventoId}/registros", eventoB).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.evento.id").value((int) eventoB))
                .andExpect(jsonPath("$.possuiRegistros").value(false))
                .andExpect(jsonPath("$.totais.entradasAtivasCentavos").value(0))
                .andExpect(jsonPath("$.totais.saidasAtivasCentavos").value(0))
                .andExpect(jsonPath("$.totais.entradasPrevistasPendentesCentavos").value(0))
                .andExpect(jsonPath("$.totais.saidasPrevistasPendentesCentavos").value(0))
                .andExpect(jsonPath("$.solicitacoes", empty()))
                .andExpect(jsonPath("$.compras", empty()))
                .andExpect(jsonPath("$.movimentacoes", empty()))
                .andExpect(jsonPath("$.previsoes", empty()));

        // Evento inexistente retorna 404 para perfil financeiro.
        mvc.perform(get("/api/financeiro/eventos/99999/registros").session(login("gestorfin")))
                .andExpect(status().isNotFound());

        // Perfis sem acesso financeiro recebem 403 tanto para Evento existente quanto inexistente.
        for (String apelido : List.of("gestorcomum", "liderchassi", "membro-chassi", "orientador")) {
            mvc.perform(get("/api/financeiro/eventos/{eventoId}/registros", eventoA).session(login(apelido)))
                    .andExpect(status().isForbidden());
            mvc.perform(get("/api/financeiro/eventos/99999/registros").session(login(apelido)))
                    .andExpect(status().isForbidden());
        }
    }

    private long criarFornecedor(String nome) {
        return jdbc.queryForObject(
                "INSERT INTO fornecedores (nome, ativo) VALUES (?, true) RETURNING id",
                Long.class, nome);
    }

    private CenaCompra criarEAprovarCompra(String titulo, String escopo, List<Long> subsistemas, Long evento, long valor)
            throws Exception {
        String resp = mvc.perform(json(post("/api/financeiro/solicitacoes"), """
                {"titulo":"%s","escopo":"%s","subsistemaIds":%s,"eventoId":%d,
                 "itens":[{"descricao":"Item único","quantidade":1,"unidade":"un"}]}
                """.formatted(titulo, escopo, subsistemas, evento)).session(login("capitao")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long solId = ((Number) JsonPath.read(resp, "$.id")).longValue();
        long itemId = ((Number) JsonPath.read(resp, "$.itens[0].id")).longValue();
        long orc1 = addOrc(solId, f1, valor, itemId);
        addOrc(solId, f2, valor + 2000, itemId);
        addOrc(solId, f3, valor + 4000, itemId);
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
        long compraId = ((Number) JsonPath.read(aprovada, "$.compra.id")).longValue();
        return new CenaCompra(solId, compraId);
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

    private record CenaCompra(long solicitacaoId, long compraId) {
    }
}
