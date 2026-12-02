package com.procobajaerp.backend.documentacao.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;

import com.jayway.jsonpath.JsonPath;
import com.procobajaerp.backend.TesteDeIntegracao;
import com.procobajaerp.backend.equipe.domain.Perfil;

import tools.jackson.databind.json.JsonMapper;

class CategoriasClassificacaoControllerTest extends TesteDeIntegracao {

    @Autowired
    private JsonMapper jsonMapper;

    private long capitao;
    private long gestorFin;
    private long chassi;
    private long eletronica;
    private long categoriaRegulamento;

    @BeforeEach
    void montarCenario() {
        capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        usuario("gestorcomum", Perfil.GESTOR, null);
        gestorFin = usuario("gestorfin", Perfil.GESTOR, null);
        gestorFinanceiro(gestorFin, capitao);
        chassi = subsistemaComLider("Chassi", "liderchassi");
        eletronica = subsistemaComLider("Eletronica", "lidereletronica");
        usuario("membrochassi", Perfil.MEMBRO, chassi);

        categoriaRegulamento = jdbc.queryForObject(
                "INSERT INTO categorias_documentos (nome, descricao) VALUES ('Regulamentos', 'Normas') RETURNING id",
                Long.class);
    }

    @Test
    void gerenciaCategoriasSemAlterarAcesso() throws Exception {
        MockHttpSession sessaoGestor = login("gestorcomum");
        MockHttpSession sessaoLider = login("liderchassi");

        String criada = mvc.perform(json(post("/api/documentos/categorias").session(sessaoGestor),
                        jsonMapper.writeValueAsString(Map.of("nome", "Desenhos CAD", "descricao", "Modelos 3D"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value("Desenhos CAD"))
                .andReturn().getResponse().getContentAsString();
        long novaCategoriaId = ((Number) JsonPath.read(criada, "$.id")).longValue();

        // Duplicidade case-insensitive retorna 409
        mvc.perform(json(post("/api/documentos/categorias").session(sessaoGestor),
                        jsonMapper.writeValueAsString(Map.of("nome", "desenhos cad"))))
                .andExpect(status().isConflict());

        // Líder não pode criar ou editar categoria (403)
        mvc.perform(json(post("/api/documentos/categorias").session(sessaoLider),
                        jsonMapper.writeValueAsString(Map.of("nome", "Outra"))))
                .andExpect(status().isForbidden());

        // Renomear categoria
        mvc.perform(json(put("/api/documentos/categorias/" + novaCategoriaId).session(sessaoGestor),
                        jsonMapper.writeValueAsString(Map.of("nome", "CAD e Manufatura", "descricao", "Atualizada"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("CAD e Manufatura"));

        // Mudar documento ADMIN_CONFIDENCIAL de categoria mantém confidencialidade e registra histórico
        long docAdmin = inserirDoc("drv-admin", "Contrato Patrocínio", "ADMIN_CONFIDENCIAL", false);
        mvc.perform(json(put("/api/documentos/" + docAdmin + "/categoria").session(sessaoGestor),
                        jsonMapper.writeValueAsString(Map.of("categoriaId", novaCategoriaId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoria.id").value(novaCategoriaId))
                .andExpect(jsonPath("$.confidencialidade").value("ADMIN_CONFIDENCIAL"));

        mvc.perform(get("/api/documentos/" + docAdmin + "/historico").session(sessaoGestor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].operacao").value("ALTERACAO_CATEGORIA"));
    }

    @Test
    void reclassificacaoExigeConfirmacaoNaAmpliacaoERestringeFinanceiroAGestorFinanceiroOuCapitao() throws Exception {
        MockHttpSession sessaoCapitao = login("capitao");
        MockHttpSession sessaoGestorComum = login("gestorcomum");
        MockHttpSession sessaoGestorFin = login("gestorfin");
        MockHttpSession sessaoMembroChassi = login("membrochassi");

        long docId = inserirDoc("drv-fin", "Balanco Anual", "ADMIN_CONFIDENCIAL", false);

        // Gestor comum NÃO pode reclassificar para FINANCEIRO_CONFIDENCIAL (403)
        mvc.perform(json(put("/api/documentos/" + docId + "/classificacao").session(sessaoGestorComum),
                        jsonMapper.writeValueAsString(Map.of(
                                "confidencialidade", "FINANCEIRO_CONFIDENCIAL",
                                "restritoASubsistemas", false,
                                "confirmouConferenciaConteudoEHistorico", false,
                                "motivo", "Passando para financeiro"))))
                .andExpect(status().isForbidden());

        // Gestor Financeiro estreita acesso ADMIN_CONFIDENCIAL -> FINANCEIRO_CONFIDENCIAL (sem ampliação)
        mvc.perform(json(put("/api/documentos/" + docId + "/classificacao").session(sessaoGestorFin),
                        jsonMapper.writeValueAsString(Map.of(
                                "confidencialidade", "FINANCEIRO_CONFIDENCIAL",
                                "restritoASubsistemas", false,
                                "confirmouConferenciaConteudoEHistorico", false,
                                "motivo", "Conteúdo fiscal restrito"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confidencialidade").value("FINANCEIRO_CONFIDENCIAL"));

        // Gestor comum perde visibilidade (404) e não altera o documento financeiro
        mvc.perform(get("/api/documentos/" + docId).session(sessaoGestorComum))
                .andExpect(status().isNotFound());

        // Ampliar de FINANCEIRO_CONFIDENCIAL para COMUM restrito [Chassi] sem confirmação -> 422 acionável
        mvc.perform(json(put("/api/documentos/" + docId + "/classificacao").session(sessaoCapitao),
                        jsonMapper.writeValueAsString(Map.of(
                                "confidencialidade", "COMUM",
                                "restritoASubsistemas", true,
                                "subsistemasAutorizadosIds", List.of(chassi),
                                "confirmouConferenciaConteudoEHistorico", false,
                                "motivo", "Tentativa sem conferência"))))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.requerConfirmacaoAmpliacaoAcesso").value(true));

        // Com confirmação explícita: amplia para COMUM restrito [Chassi] e grava histórico JSONB
        mvc.perform(json(put("/api/documentos/" + docId + "/classificacao").session(sessaoGestorFin),
                        jsonMapper.writeValueAsString(Map.of(
                                "confidencialidade", "COMUM",
                                "restritoASubsistemas", true,
                                "subsistemasAutorizadosIds", List.of(chassi),
                                "confirmouConferenciaConteudoEHistorico", true,
                                "motivo", "Histórico revisado"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confidencialidade").value("COMUM"))
                .andExpect(jsonPath("$.restritoASubsistemas").value(true))
                .andExpect(jsonPath("$.subsistemasAutorizados", hasSize(1)));

        // Membro do Chassi passa a consultar o documento; inclusão de Eletrônica também exige confirmação
        mvc.perform(get("/api/documentos/" + docId).session(sessaoMembroChassi))
                .andExpect(status().isOk());

        mvc.perform(json(put("/api/documentos/" + docId + "/classificacao").session(sessaoGestorComum),
                        jsonMapper.writeValueAsString(Map.of(
                                "confidencialidade", "COMUM",
                                "restritoASubsistemas", true,
                                "subsistemasAutorizadosIds", List.of(chassi, eletronica),
                                "confirmouConferenciaConteudoEHistorico", false,
                                "motivo", "Incluir Eletronica"))))
                .andExpect(status().isUnprocessableContent());

        mvc.perform(get("/api/documentos/" + docId + "/historico").session(sessaoCapitao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].operacao").value("RECLASSIFICACAO"))
                .andExpect(jsonPath("$[0].dadosAnteriores.confidencialidade").value("FINANCEIRO_CONFIDENCIAL"))
                .andExpect(jsonPath("$[0].dadosNovos.confidencialidade").value("COMUM"));
    }

    private long inserirDoc(String driveId, String nome, String conf, boolean restrito) {
        return jdbc.queryForObject("""
                INSERT INTO documentos (drive_file_id, nome, mime_type, tamanho_bytes, categoria_id,
                    confidencialidade, enviado_por_usuario_id, ativo, restrito_a_subsistemas)
                VALUES (?, ?, 'application/pdf', 2048, ?, ?::confidencialidade_documento, ?, true, ?)
                RETURNING id""", Long.class, driveId, nome, categoriaRegulamento, conf, capitao, restrito);
    }
}
