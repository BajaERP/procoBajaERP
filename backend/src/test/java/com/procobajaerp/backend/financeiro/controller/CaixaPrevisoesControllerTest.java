package com.procobajaerp.backend.financeiro.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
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

/** Categorias financeiras, Movimentações de caixa e Previsões avulsas (#72). */
class CaixaPrevisoesControllerTest extends TesteDeIntegracao {

    private long capitao;
    private long gestorFin;
    private long chassi;
    private long eventoId;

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
    }

    @Test
    void restringeOperacoesEConsultasAPerfisFinanceirosEValidaCategoriasIncompativeis() throws Exception {
        // Perfis sem acesso financeiro (inclusive GESTOR comum) recebem 403 em todas as rotas.
        for (String apelido : List.of("gestorcomum", "liderchassi", "membro-chassi", "orientador")) {
            mvc.perform(get("/api/financeiro/categorias").session(login(apelido)))
                    .andExpect(status().isForbidden());
            mvc.perform(get("/api/financeiro/movimentacoes").session(login(apelido)))
                    .andExpect(status().isForbidden());
            mvc.perform(get("/api/financeiro/previsoes").session(login(apelido)))
                    .andExpect(status().isForbidden());
            mvc.perform(json(post("/api/financeiro/movimentacoes"), """
                    {"tipo":"ENTRADA","categoriaId":1,"valorCentavos":1000,"dataMovimentacao":"2026-12-02","descricao":"Teste"}
                    """).session(login(apelido)))
                    .andExpect(status().isForbidden());
        }

        // Cria categorias de ENTRADA e SAIDA.
        long catEntrada = criarCategoria("capitao", "Patrocínio", "ENTRADA");
        long catSaida = criarCategoria("gestorfin", "Inscrição e taxas", "SAIDA");

        // Nome duplicado no mesmo tipo gera 409; mesmo nome em outro tipo funciona.
        mvc.perform(json(post("/api/financeiro/categorias"), """
                {"nome":"patrocínio","tipo":"ENTRADA"}
                """).session(login("capitao")))
                .andExpect(status().isConflict());
        long catInativa = criarCategoria("capitao", "Taxa antiga", "SAIDA");
        mvc.perform(json(put("/api/financeiro/categorias/{id}", catInativa), """
                {"nome":"Taxa antiga","tipo":"SAIDA","ativo":false}
                """).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(false));

        // Categoria incompatível com tipo (SAIDA em ENTRADA) e inativa são recusadas com 422.
        mvc.perform(json(post("/api/financeiro/movimentacoes"), """
                {"tipo":"ENTRADA","categoriaId":%d,"valorCentavos":50000,"dataMovimentacao":"2026-12-02","descricao":"Categoria errada"}
                """.formatted(catSaida)).session(login("gestorfin")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("CATEGORIA_INCOMPATIVEL"));

        mvc.perform(json(post("/api/financeiro/previsoes"), """
                {"tipo":"ENTRADA","categoriaId":%d,"valorEstimadoCentavos":50000,"dataPrevista":"2026-12-10","descricao":"Categoria errada"}
                """.formatted(catSaida)).session(login("capitao")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("CATEGORIA_INCOMPATIVEL"));

        mvc.perform(json(post("/api/financeiro/movimentacoes"), """
                {"tipo":"SAIDA","categoriaId":%d,"valorCentavos":1000,"dataMovimentacao":"2026-12-02","descricao":"Inativa"}
                """.formatted(catInativa)).session(login("capitao")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("CATEGORIA_INATIVA"));

        // Registra Entrada avulsa válida e garante que o tipo da Categoria em uso não pode mais mudar (409).
        String movResp = mvc.perform(json(post("/api/financeiro/movimentacoes"), """
                {"tipo":"ENTRADA","categoriaId":%d,"valorCentavos":250000,"dataMovimentacao":"2026-12-02",
                 "descricao":"Cota ouro patrocinador","eventoId":%d}
                """.formatted(catEntrada, eventoId)).session(login("gestorfin")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("ENTRADA"))
                .andExpect(jsonPath("$.origem").value("AVULSA"))
                .andExpect(jsonPath("$.situacao").value("ATIVA"))
                .andExpect(jsonPath("$.valorCentavos").value(250000))
                .andExpect(jsonPath("$.evento.id").value((int) eventoId))
                .andReturn().getResponse().getContentAsString();
        long movId = ((Number) JsonPath.read(movResp, "$.id")).longValue();

        mvc.perform(json(put("/api/financeiro/categorias/{id}", catEntrada), """
                {"nome":"Patrocínio","tipo":"SAIDA","ativo":true}
                """).session(login("capitao")))
                .andExpect(status().isConflict());

        // Cancela Movimentação com justificativa e confirma preservação no histórico.
        mvc.perform(json(post("/api/financeiro/movimentacoes/{id}/cancelamento", movId), """
                {"motivo":"Lançamento digitado no valor incorreto"}
                """).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("CANCELADA"))
                .andExpect(jsonPath("$.canceladaPor.id").value((int) capitao))
                .andExpect(jsonPath("$.canceladaEm").value(notNullValue()))
                .andExpect(jsonPath("$.justificativaCancelamento").value("Lançamento digitado no valor incorreto"));

        mvc.perform(get("/api/financeiro/movimentacoes?situacao=CANCELADA").session(login("gestorfin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value((int) movId));

        // Segundo cancelamento falha com 409.
        mvc.perform(json(post("/api/financeiro/movimentacoes/{id}/cancelamento", movId), """
                {"motivo":"Repetido"}
                """).session(login("capitao")))
                .andExpect(status().isConflict());
    }

    @Test
    void realizaPrevisaoAvulsaReabreAoCancelarMovimentacaoECancelaPrevisaoComRastreio() throws Exception {
        long catEntrada = criarCategoria("capitao", "Auxílio institucional", "ENTRADA");

        String prevResp = mvc.perform(json(post("/api/financeiro/previsoes"), """
                {"tipo":"ENTRADA","categoriaId":%d,"valorEstimadoCentavos":100000,"dataPrevista":"2026-12-15",
                 "descricao":"Auxílio viagem UTFPR","eventoId":%d}
                """.formatted(catEntrada, eventoId)).session(login("gestorfin")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.situacao").value("PENDENTE"))
                .andExpect(jsonPath("$.movimentacaoEfetiva").value(nullValue()))
                .andReturn().getResponse().getContentAsString();
        long prevId = ((Number) JsonPath.read(prevResp, "$.id")).longValue();

        // Realiza Previsão avulsa -> cria Movimentação efetiva na mesma transação.
        String realizadaResp = mvc.perform(json(post("/api/financeiro/previsoes/{id}/realizacao", prevId), """
                {"valorEfetivoCentavos":98000,"dataMovimentacao":"2026-12-14","descricao":"Auxílio UTFPR depositado"}
                """).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("REALIZADA"))
                .andExpect(jsonPath("$.movimentacaoEfetivaId").value(notNullValue()))
                .andExpect(jsonPath("$.movimentacaoEfetiva.valorCentavos").value(98000))
                .andExpect(jsonPath("$.movimentacaoEfetiva.situacao").value("ATIVA"))
                .andReturn().getResponse().getContentAsString();
        long movEfetivaId = ((Number) JsonPath.read(realizadaResp, "$.movimentacaoEfetivaId")).longValue();

        // Ao cancelar a Movimentação efetiva avulsa, a Previsão retorna para PENDENTE (movimentacaoEfetivaId = null).
        mvc.perform(json(post("/api/financeiro/movimentacoes/{id}/cancelamento", movEfetivaId), """
                {"motivo":"Depósito devolvido pelo banco"}
                """).session(login("gestorfin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("CANCELADA"));

        mvc.perform(get("/api/financeiro/previsoes/{id}", prevId).session(login("gestorfin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("PENDENTE"))
                .andExpect(jsonPath("$.movimentacaoEfetivaId").value(nullValue()));

        // Cancela Previsão definitivamente com motivo rastreável.
        mvc.perform(json(post("/api/financeiro/previsoes/{id}/cancelamento", prevId), """
                {"motivo":"Verba realocada para o próximo semestre"}
                """).session(login("capitao")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("CANCELADA"))
                .andExpect(jsonPath("$.canceladaPor.id").value((int) capitao))
                .andExpect(jsonPath("$.motivoCancelamento").value("Verba realocada para o próximo semestre"));
    }

    private long criarCategoria(String apelido, String nome, String tipo) throws Exception {
        String resp = mvc.perform(json(post("/api/financeiro/categorias"), """
                {"nome":"%s","tipo":"%s"}
                """.formatted(nome, tipo)).session(login(apelido)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(resp, "$.id")).longValue();
    }
}
