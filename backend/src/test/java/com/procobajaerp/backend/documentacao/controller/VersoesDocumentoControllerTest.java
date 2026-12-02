package com.procobajaerp.backend.documentacao.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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

class VersoesDocumentoControllerTest extends TesteDeIntegracao {

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private DriveEmMemoriaAdapter drive;

    private long chassi;
    private long categoriaId;

    @BeforeEach
    void montarCenario() {
        drive.limpar();
        usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        chassi = subsistemaComLider("Chassi", "liderchassi");
        usuario("membrochassi", Perfil.MEMBRO, chassi);
        long eletronica = subsistemaComLider("Eletronica", "lidereletronica");
        usuario("membroeletronica", Perfil.MEMBRO, eletronica);

        categoriaId = jdbc.queryForObject(
                "INSERT INTO categorias_documentos (nome) VALUES ('Manuais') RETURNING id",
                Long.class);
    }

    @Test
    void publicaVersoesPreservaAssociacoesSincronizaPreErpEControlaIndisponibilidadeEAutorizacao() throws Exception {
        MockHttpSession sessaoCapitao = login("capitao");
        MockHttpSession sessaoMembroChassi = login("membrochassi");
        MockHttpSession sessaoMembroEletronica = login("membroeletronica");

        // Membro Chassi envia documento COMUM restrito ao Chassi
        String docJson = mvc.perform(multipart("/api/documentos")
                        .file(new MockMultipartFile(
                                "arquivo", "manual.pdf", MediaType.APPLICATION_PDF_VALUE, "V1-BYTES".getBytes(StandardCharsets.UTF_8)))
                        .file(new MockMultipartFile(
                                "metadados", "", MediaType.APPLICATION_JSON_VALUE,
                                jsonMapper.writeValueAsBytes(Map.of(
                                        "nome", "Manual Chassi",
                                        "categoriaId", categoriaId,
                                        "confidencialidade", "COMUM",
                                        "restritoASubsistemas", true,
                                        "subsistemasAutorizadosIds", List.of(chassi),
                                        "subsistemasAssociadosIds", List.of(chassi)))))
                        .with(csrf())
                        .session(sessaoMembroChassi))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long docId = ((Number) JsonPath.read(docJson, "$.id")).longValue();
        String driveFileId = JsonPath.read(docJson, "$.driveFileId");
        long versao1Id = ((Number) JsonPath.read(docJson, "$.versoes[0].id")).longValue();
        String rev1Id = JsonPath.read(docJson, "$.versoes[0].driveRevisionId");

        // Autor publica v2 mantendo Associações intactas
        mvc.perform(multipart("/api/documentos/" + docId + "/versoes")
                        .file(new MockMultipartFile(
                                "arquivo", "manual-v2.pdf", MediaType.APPLICATION_PDF_VALUE, "V2-BYTES".getBytes(StandardCharsets.UTF_8)))
                        .file(new MockMultipartFile(
                                "metadados", "", MediaType.APPLICATION_JSON_VALUE,
                                jsonMapper.writeValueAsBytes(Map.of("rotuloVersao", "v2", "observacoes", "Correção CAD"))))
                        .with(csrf())
                        .session(sessaoMembroChassi))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.versoes", hasSize(2)))
                .andExpect(jsonPath("$.subsistemasAssociados", hasSize(1)));

        // Falha temporária no Drive mantém v2 ativa e não cria versão fantasma
        drive.simularFalhaProximaOperacao("Falha temporária no Drive.");
        mvc.perform(multipart("/api/documentos/" + docId + "/versoes")
                        .file(new MockMultipartFile(
                                "arquivo", "manual-v3.pdf", MediaType.APPLICATION_PDF_VALUE, "V3-BYTES".getBytes(StandardCharsets.UTF_8)))
                        .with(csrf())
                        .session(sessaoMembroChassi))
                .andExpect(status().isServiceUnavailable());

        // Marca v1 como indisponível no Drive -> lista sinaliza "Versão indisponível no Drive" e download responde 410 Gone
        drive.marcarVersaoIndisponivel(driveFileId, rev1Id);
        mvc.perform(get("/api/documentos/" + docId + "/versoes").session(sessaoMembroChassi))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].disponivelNoDrive").value(true))
                .andExpect(jsonPath("$[1].disponivelNoDrive").value(false))
                .andExpect(jsonPath("$[1].mensagemIndisponibilidade").value("Versão indisponível no Drive"));

        mvc.perform(get("/api/documentos/" + docId + "/versoes/" + versao1Id + "/download").session(sessaoMembroChassi))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.versaoIndisponivel").value(true));

        // Download do conteúdo atual devolve v2
        mvc.perform(get("/api/documentos/" + docId + "/conteudo").session(sessaoMembroChassi))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("attachment")))
                .andExpect(content().bytes("V2-BYTES".getBytes(StandardCharsets.UTF_8)));

        // Membro de outro Subsistema NÃO baixa nem lista mesmo sabendo o ID (404)
        mvc.perform(get("/api/documentos/" + docId + "/conteudo").session(sessaoMembroEletronica))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/documentos/" + docId + "/versoes/" + versao1Id + "/download").session(sessaoMembroEletronica))
                .andExpect(status().isNotFound());

        // Se o Capitão reclassifica para ADMIN_CONFIDENCIAL, o autor original perde acesso e recebe 404 ao tentar publicar v3
        mvc.perform(json(put("/api/documentos/" + docId + "/classificacao").session(sessaoCapitao),
                        jsonMapper.writeValueAsString(Map.of(
                                "confidencialidade", "ADMIN_CONFIDENCIAL",
                                "restritoASubsistemas", false,
                                "confirmouConferenciaConteudoEHistorico", false,
                                "motivo", "Restrito diretoria"))))
                .andExpect(status().isOk());

        mvc.perform(multipart("/api/documentos/" + docId + "/versoes")
                        .file(new MockMultipartFile(
                                "arquivo", "manual-v3.pdf", MediaType.APPLICATION_PDF_VALUE, "V3".getBytes(StandardCharsets.UTF_8)))
                        .with(csrf())
                        .session(sessaoMembroChassi))
                .andExpect(status().isNotFound());
    }
}
