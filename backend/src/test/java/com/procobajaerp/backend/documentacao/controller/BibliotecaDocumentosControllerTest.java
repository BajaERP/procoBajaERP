package com.procobajaerp.backend.documentacao.controller;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import com.procobajaerp.backend.TesteDeIntegracao;
import com.procobajaerp.backend.equipe.domain.Perfil;

class BibliotecaDocumentosControllerTest extends TesteDeIntegracao {

    private long capitao;
    private long gestorComum;
    private long gestorFinanceiro;
    private long chassi;
    private long eletronica;
    private long categoriaId;

    private long docComumEquipe;
    private long docRestritoChassi;
    private long docRestritoEletronicaAssociadoChassi;
    private long docAdminConfidencial;
    private long docFinanceiroConfidencial;

    @BeforeEach
    void montarCenario() {
        capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        gestorComum = usuario("gestorcomum", Perfil.GESTOR, null);
        gestorFinanceiro = usuario("gestorfin", Perfil.GESTOR, null);
        gestorFinanceiro(gestorFinanceiro, capitao);

        chassi = subsistemaComLider("Chassi", "liderchassi");
        eletronica = subsistemaComLider("Eletronica", "lidereletronica");
        usuario("membrochassi", Perfil.MEMBRO, chassi);
        usuario("membroeletronica", Perfil.MEMBRO, eletronica);
        usuario("orientador", Perfil.ORIENTADOR, null);

        categoriaId = jdbc.queryForObject(
                "INSERT INTO categorias_documentos (nome, descricao) VALUES ('Regulamentos', 'Docs gerais') RETURNING id",
                Long.class);

        docComumEquipe = inserirDoc("drv-1", "Manual Geral", "COMUM", false, capitao);
        docRestritoChassi = inserirDoc("drv-2", "Projeto Gabarito Chassi", "COMUM", true, capitao);
        jdbc.update("INSERT INTO documentos_acessos_subsistemas (documento_id, subsistema_id) VALUES (?, ?)",
                docRestritoChassi, chassi);
        jdbc.update("INSERT INTO documentos_subsistemas (documento_id, subsistema_id) VALUES (?, ?)",
                docRestritoChassi, chassi);

        // Associado tematicamente ao Chassi, mas acesso restrito somente à Eletrônica!
        docRestritoEletronicaAssociadoChassi = inserirDoc("drv-3", "Telemetria Restrita", "COMUM", true, capitao);
        jdbc.update("INSERT INTO documentos_subsistemas (documento_id, subsistema_id) VALUES (?, ?)",
                docRestritoEletronicaAssociadoChassi, chassi);
        jdbc.update("INSERT INTO documentos_acessos_subsistemas (documento_id, subsistema_id) VALUES (?, ?)",
                docRestritoEletronicaAssociadoChassi, eletronica);

        docAdminConfidencial = inserirDoc("drv-4", "Ata Disciplinar Administrativa", "ADMIN_CONFIDENCIAL", false, capitao);
        jdbc.update("INSERT INTO documentos_subsistemas (documento_id, subsistema_id) VALUES (?, ?)",
                docAdminConfidencial, chassi);

        docFinanceiroConfidencial = inserirDoc("drv-5", "Planilha Fiscal Baja", "FINANCEIRO_CONFIDENCIAL", false, gestorFinanceiro);
        jdbc.update("INSERT INTO historico_operacoes_documentos (documento_id, operado_por_usuario_id, operacao, dados_novos) "
                        + "VALUES (?, ?, 'ENVIO', '{\"confidencialidade\":\"FINANCEIRO_CONFIDENCIAL\"}'::jsonb)",
                docFinanceiroConfidencial, gestorFinanceiro);
    }

    @Test
    void aplicaMatrizDeConsultaEmListagemBuscaAssociacaoEDetalhe() throws Exception {
        MockHttpSession sessaoCapitao = login("capitao");
        MockHttpSession sessaoGestorComum = login("gestorcomum");
        MockHttpSession sessaoGestorFin = login("gestorfin");
        MockHttpSession sessaoLiderChassi = login("liderchassi");
        MockHttpSession sessaoMembroChassi = login("membrochassi");
        MockHttpSession sessaoMembroEletronica = login("membroeletronica");
        MockHttpSession sessaoOrientador = login("orientador");

        // Capitão e Gestor Financeiro enxergam todos os 5 documentos
        mvc.perform(get("/api/documentos").session(sessaoCapitao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(5)))
                .andExpect(jsonPath("$.capacidadesModulo.podeEnviarFinanceiroConfidencial").value(true));

        mvc.perform(get("/api/documentos").session(sessaoGestorFin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(5)))
                .andExpect(jsonPath("$.capacidadesModulo.podeEnviarFinanceiroConfidencial").value(true));

        // Gestor comum vê 4 documentos, NÃO vê Financeiro confidencial (nem na busca nem por ID direto)
        mvc.perform(get("/api/documentos").session(sessaoGestorComum))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(4)))
                .andExpect(jsonPath("$.capacidadesModulo.podeEnviarFinanceiroConfidencial").value(false));
        mvc.perform(get("/api/documentos").param("busca", "Fiscal").session(sessaoGestorComum))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(0)));
        mvc.perform(get("/api/documentos/" + docFinanceiroConfidencial).session(sessaoGestorComum))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/documentos/" + docFinanceiroConfidencial + "/historico").session(sessaoGestorComum))
                .andExpect(status().isNotFound());

        // Líder e Membro do Chassi veem Manual Geral + Projeto Gabarito Chassi (2 itens)
        mvc.perform(get("/api/documentos").session(sessaoLiderChassi))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens[*].id", containsInAnyOrder((int) docComumEquipe, (int) docRestritoChassi)));
        mvc.perform(get("/api/documentos").session(sessaoMembroChassi))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens[*].id", containsInAnyOrder((int) docComumEquipe, (int) docRestritoChassi)));

        // Busca por Associação temática do Chassi NÃO vaza documento restrito à Eletrônica nem Admin Confidencial!
        mvc.perform(get("/api/documentos/associacoes/subsistema/" + chassi).session(sessaoMembroChassi))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(docRestritoChassi));
        mvc.perform(get("/api/documentos/" + docRestritoEletronicaAssociadoChassi).session(sessaoMembroChassi))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/documentos/" + docAdminConfidencial).session(sessaoMembroChassi))
                .andExpect(status().isNotFound());

        // Membro da Eletrônica vê Manual Geral + Telemetria Restrita (não vê Projeto Gabarito Chassi)
        mvc.perform(get("/api/documentos").session(sessaoMembroEletronica))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens[*].id",
                        containsInAnyOrder((int) docComumEquipe, (int) docRestritoEletronicaAssociadoChassi)));
        mvc.perform(get("/api/documentos/" + docRestritoChassi).session(sessaoMembroEletronica))
                .andExpect(status().isNotFound());

        // Orientador vê somente Comum de equipe (Manual Geral)
        mvc.perform(get("/api/documentos").session(sessaoOrientador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].id").value(docComumEquipe));
        mvc.perform(get("/api/documentos/" + docRestritoChassi).session(sessaoOrientador))
                .andExpect(status().isNotFound());

        // Histórico visível para Gestor Financeiro
        mvc.perform(get("/api/documentos/" + docFinanceiroConfidencial + "/historico").session(sessaoGestorFin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].operacao").value("ENVIO"));
    }

    private long inserirDoc(String driveId, String nome, String conf, boolean restrito, long enviadoPor) {
        return jdbc.queryForObject("""
                INSERT INTO documentos (drive_file_id, nome, mime_type, tamanho_bytes, categoria_id,
                    confidencialidade, enviado_por_usuario_id, ativo, restrito_a_subsistemas)
                VALUES (?, ?, 'application/pdf', 1024, ?, ?::confidencialidade_documento, ?, true, ?)
                RETURNING id""", Long.class, driveId, nome, categoriaId, conf, enviadoPor, restrito);
    }
}
