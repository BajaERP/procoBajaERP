package com.procobajaerp.backend.documentacao.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;

import com.jayway.jsonpath.JsonPath;
import com.procobajaerp.backend.TesteDeIntegracao;
import com.procobajaerp.backend.documentacao.drive.DriveEmMemoriaAdapter;
import com.procobajaerp.backend.equipe.domain.Perfil;

import tools.jackson.databind.json.JsonMapper;

class ExclusaoRestauracaoDocumentoControllerTest extends TesteDeIntegracao {

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private DriveEmMemoriaAdapter drive;

    private long chassi;
    private long eletronica;
    private long categoriaId;

    @BeforeEach
    void montarCenario() {
        drive.limpar();
        long capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        long gestorFin = usuario("gestorfin", Perfil.GESTOR, null);
        gestorFinanceiro(gestorFin, capitao);
        usuario("gestorcomum", Perfil.GESTOR, null);
        chassi = subsistemaComLider("Chassi", "liderchassi");
        eletronica = subsistemaComLider("Eletronica", "lidereletronica");
        usuario("membrochassi", Perfil.MEMBRO, chassi);

        categoriaId = jdbc.queryForObject(
                "INSERT INTO categorias_documentos (nome) VALUES ('Arquivo Geral') RETURNING id",
                Long.class);
    }

    @Test
    void fluxoDeSolicitacaoReprovacaoFalhaDriveRetentativaERestauracao() throws Exception {
        MockHttpSession sessaoCapitao = login("capitao");
        MockHttpSession sessaoLiderChassi = login("liderchassi");
        MockHttpSession sessaoLiderEletronica = login("lidereletronica");
        MockHttpSession sessaoMembroChassi = login("membrochassi");

        // Envia documento associado e restrito ao Chassi
        String docJson = mvc.perform(multipart("/api/documentos")
                        .file(new MockMultipartFile(
                                "arquivo", "doc-chassi.pdf", MediaType.APPLICATION_PDF_VALUE, "BYTES".getBytes(StandardCharsets.UTF_8)))
                        .file(new MockMultipartFile(
                                "metadados", "", MediaType.APPLICATION_JSON_VALUE,
                                jsonMapper.writeValueAsBytes(Map.of(
                                        "nome", "Relatório Solda Chassi",
                                        "categoriaId", categoriaId,
                                        "confidencialidade", "COMUM",
                                        "restritoASubsistemas", true,
                                        "subsistemasAutorizadosIds", List.of(chassi),
                                        "subsistemasAssociadosIds", List.of(chassi)))))
                        .with(csrf())
                        .session(sessaoLiderChassi))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long docId = ((Number) JsonPath.read(docJson, "$.id")).longValue();

        // Membro e Líder de outro subsistema não solicitam exclusão (403 / 404)
        mvc.perform(json(post("/api/documentos/" + docId + "/solicitacoes-exclusao").session(sessaoMembroChassi),
                        jsonMapper.writeValueAsString(Map.of("motivo", "Quero apagar"))))
                .andExpect(status().isForbidden());
        mvc.perform(json(post("/api/documentos/" + docId + "/solicitacoes-exclusao").session(sessaoLiderEletronica),
                        jsonMapper.writeValueAsString(Map.of("motivo", "Fora do contexto"))))
                .andExpect(status().isNotFound());

        // Líder do Chassi solicita exclusão -> Capitão reprova preservando histórico
        String solReprovadaJson = mvc.perform(json(post("/api/documentos/" + docId + "/solicitacoes-exclusao").session(sessaoLiderChassi),
                        jsonMapper.writeValueAsString(Map.of("motivo", "Versão substituída"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDENTE"))
                .andReturn().getResponse().getContentAsString();
        long solReprovadaId = ((Number) JsonPath.read(solReprovadaJson, "$.id")).longValue();

        // Segunda pendência simultânea retorna 409 Conflict
        mvc.perform(json(post("/api/documentos/" + docId + "/solicitacoes-exclusao").session(sessaoLiderChassi),
                        jsonMapper.writeValueAsString(Map.of("motivo", "Duplicada"))))
                .andExpect(status().isConflict());

        // Líder não decide a própria solicitação (403)
        mvc.perform(json(post("/api/documentos/solicitacoes-exclusao/" + solReprovadaId + "/decisao").session(sessaoLiderChassi),
                        jsonMapper.writeValueAsString(Map.of("decisao", "APROVAR"))))
                .andExpect(status().isForbidden());

        mvc.perform(json(post("/api/documentos/solicitacoes-exclusao/" + solReprovadaId + "/decisao").session(sessaoCapitao),
                        jsonMapper.writeValueAsString(Map.of("decisao", "REPROVAR", "justificativa", "Ainda é referência."))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REPROVADA"));

        // Nova solicitação -> Aprovada com falha simulada do Drive: status vira APROVADA, documento permanece ativo!
        String solAprovadaJson = mvc.perform(json(post("/api/documentos/" + docId + "/solicitacoes-exclusao").session(sessaoLiderChassi),
                        jsonMapper.writeValueAsString(Map.of("motivo", "Consolidado em novo arquivo"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long solAprovadaId = ((Number) JsonPath.read(solAprovadaJson, "$.id")).longValue();

        drive.simularFalhaProximaOperacao("Timeout no envio à lixeira.");
        mvc.perform(json(post("/api/documentos/solicitacoes-exclusao/" + solAprovadaId + "/decisao").session(sessaoCapitao),
                        jsonMapper.writeValueAsString(Map.of("decisao", "APROVAR", "justificativa", "Pode arquivar na lixeira."))))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.solicitacaoId").value(solAprovadaId))
                .andExpect(jsonPath("$.statusSolicitacao").value("APROVADA"));

        // Documento segue ativo na biblioteca e solicitação está APROVADA
        mvc.perform(get("/api/documentos/" + docId).session(sessaoLiderChassi))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.ultimaSolicitacaoExclusao.status").value("APROVADA"));

        // Nova tentativa confirma no Drive -> EXECUTADA e sai da biblioteca ativa
        mvc.perform(json(post("/api/documentos/solicitacoes-exclusao/" + solAprovadaId + "/tentar-execucao").session(sessaoCapitao), ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EXECUTADA"))
                .andExpect(jsonPath("$.documentoAtivo").value(false));

        mvc.perform(get("/api/documentos").session(sessaoCapitao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(0)));
        mvc.perform(get("/api/documentos").param("incluirLixeira", "true").session(sessaoCapitao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(1)));

        // Restauração recupera cadastro ativo, Associações e Subsistemas autorizados anteriores
        mvc.perform(json(post("/api/documentos/" + docId + "/restauracao").session(sessaoCapitao), ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.subsistemasAssociados", hasSize(1)))
                .andExpect(jsonPath("$.subsistemasAutorizados", hasSize(1)));

        mvc.perform(get("/api/documentos/" + docId).session(sessaoMembroChassi))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(true));
    }

    @Test
    void documentoFinanceiroExigeGestorFinanceiroOuCapitaoParaDecidirExclusao() throws Exception {
        MockHttpSession sessaoGestorFin = login("gestorfin");
        MockHttpSession sessaoGestorComum = login("gestorcomum");

        String docFinJson = mvc.perform(multipart("/api/documentos")
                        .file(new MockMultipartFile(
                                "arquivo", "nf.pdf", MediaType.APPLICATION_PDF_VALUE, "NF".getBytes(StandardCharsets.UTF_8)))
                        .file(new MockMultipartFile(
                                "metadados", "", MediaType.APPLICATION_JSON_VALUE,
                                jsonMapper.writeValueAsBytes(Map.of(
                                        "nome", "NF Confidencial",
                                        "categoriaId", categoriaId,
                                        "confidencialidade", "FINANCEIRO_CONFIDENCIAL",
                                        "restritoASubsistemas", false))))
                        .with(csrf())
                        .session(sessaoGestorFin))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long docFinId = ((Number) JsonPath.read(docFinJson, "$.id")).longValue();

        String solJson = mvc.perform(json(post("/api/documentos/" + docFinId + "/solicitacoes-exclusao").session(sessaoGestorFin),
                        jsonMapper.writeValueAsString(Map.of("motivo", "NF substituída"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long solId = ((Number) JsonPath.read(solJson, "$.id")).longValue();

        // Gestor comum não enxerga a solicitação nem decide (404)
        mvc.perform(json(post("/api/documentos/solicitacoes-exclusao/" + solId + "/decisao").session(sessaoGestorComum),
                        jsonMapper.writeValueAsString(Map.of("decisao", "APROVAR"))))
                .andExpect(status().isNotFound());

        mvc.perform(json(post("/api/documentos/solicitacoes-exclusao/" + solId + "/decisao").session(sessaoGestorFin),
                        jsonMapper.writeValueAsString(Map.of("decisao", "APROVAR"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EXECUTADA"));
    }
}
