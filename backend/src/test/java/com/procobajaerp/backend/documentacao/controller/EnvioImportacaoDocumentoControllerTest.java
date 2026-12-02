package com.procobajaerp.backend.documentacao.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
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

class EnvioImportacaoDocumentoControllerTest extends TesteDeIntegracao {

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private DriveEmMemoriaAdapter drive;

    private long capitao;
    private long chassi;
    private long categoriaId;

    @BeforeEach
    void montarCenario() {
        drive.limpar();
        capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        long gestorFin = usuario("gestorfin", Perfil.GESTOR, null);
        gestorFinanceiro(gestorFin, capitao);
        usuario("gestorcomum", Perfil.GESTOR, null);
        chassi = subsistemaComLider("Chassi", "liderchassi");
        usuario("membrochassi", Perfil.MEMBRO, chassi);
        usuario("orientador", Perfil.ORIENTADOR, null);

        categoriaId = jdbc.queryForObject(
                "INSERT INTO categorias_documentos (nome) VALUES ('Projetos') RETURNING id",
                Long.class);
    }

    @Test
    void enviaDocumentoECopiaRevisadaComControleDeClassificacao() throws Exception {
        MockHttpSession sessaoMembro = login("membrochassi");
        MockHttpSession sessaoCapitao = login("capitao");

        MockMultipartFile arquivo = new MockMultipartFile(
                "arquivo", "chassi-rev1.pdf", MediaType.APPLICATION_PDF_VALUE, "PDF-CHASSI".getBytes(StandardCharsets.UTF_8));
        MockMultipartFile metaComumRestrito = jsonPart(Map.of(
                "nome", "Projeto Tubular Chassi",
                "categoriaId", categoriaId,
                "confidencialidade", "COMUM",
                "restritoASubsistemas", true,
                "subsistemasAutorizadosIds", List.of(chassi),
                "subsistemasAssociadosIds", List.of(chassi),
                "rotuloVersao", "v1"));

        String criado = mvc.perform(multipart("/api/documentos")
                        .file(arquivo)
                        .file(metaComumRestrito)
                        .with(csrf())
                        .session(sessaoMembro))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value("Projeto Tubular Chassi"))
                .andExpect(jsonPath("$.restritoASubsistemas").value(true))
                .andExpect(jsonPath("$.versoes", hasSize(1)))
                .andReturn().getResponse().getContentAsString();
        long originalId = ((Number) JsonPath.read(criado, "$.id")).longValue();

        // Membro não pode enviar ADMIN_CONFIDENCIAL (403)
        mvc.perform(multipart("/api/documentos")
                        .file(arquivo)
                        .file(jsonPart(Map.of(
                                "categoriaId", categoriaId,
                                "confidencialidade", "ADMIN_CONFIDENCIAL",
                                "restritoASubsistemas", false)))
                        .with(csrf())
                        .session(sessaoMembro))
                .andExpect(status().isForbidden());

        // Cópia revisada de um documento restrito mantendo o original intacto
        mvc.perform(multipart("/api/documentos/" + originalId + "/copia-revisada")
                        .file(new MockMultipartFile(
                                "arquivo", "resumo-publico.pdf", MediaType.APPLICATION_PDF_VALUE, "PUBLICO".getBytes(StandardCharsets.UTF_8)))
                        .file(jsonPart(Map.of(
                                "nome", "Projeto Tubular (Versão Pública)",
                                "categoriaId", categoriaId,
                                "confidencialidade", "COMUM",
                                "restritoASubsistemas", false,
                                "subsistemasAssociadosIds", List.of(chassi))))
                        .with(csrf())
                        .session(sessaoCapitao))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.restritoASubsistemas").value(false));

        // Falha simulada no Drive retorna 503 sem gravar no ERP; nova tentativa funciona
        drive.simularFalhaProximaOperacao("Drive indisponível temporariamente.");
        mvc.perform(multipart("/api/documentos")
                        .file(arquivo)
                        .file(jsonPart(Map.of(
                                "nome", "Tentativa Falha",
                                "categoriaId", categoriaId,
                                "confidencialidade", "COMUM",
                                "restritoASubsistemas", false)))
                        .with(csrf())
                        .session(sessaoCapitao))
                .andExpect(status().isServiceUnavailable());

        mvc.perform(get("/api/documentos").param("busca", "Tentativa Falha").session(sessaoCapitao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(0)));

        mvc.perform(multipart("/api/documentos")
                        .file(arquivo)
                        .file(jsonPart(Map.of(
                                "nome", "Tentativa Falha",
                                "categoriaId", categoriaId,
                                "confidencialidade", "COMUM",
                                "restritoASubsistemas", false)))
                        .with(csrf())
                        .session(sessaoCapitao))
                .andExpect(status().isCreated());
    }

    @Test
    void importaDoDriveVerificandoCompartilhamentoEDuplicidade() throws Exception {
        MockHttpSession sessaoCapitao = login("capitao");
        MockHttpSession sessaoGestorComum = login("gestorcomum");
        MockHttpSession sessaoGestorFin = login("gestorfin");

        String drvAmploId = drive.registrarArquivoExterno(
                "pasta-fin",
                "Planilha Aberta.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "DADOS".getBytes(StandardCharsets.UTF_8),
                false,
                "LINK_EQUIPE_AMPLO",
                List.of(new DriveEmMemoriaAdapter.VersaoInicial(
                        "rev-hist-1", "r1", OffsetDateTime.parse("2026-09-01T10:00:00-03:00"),
                        "V1".getBytes(StandardCharsets.UTF_8), true)));

        mvc.perform(get("/api/documentos/drive/pasta").param("pastaId", "pasta-fin").session(sessaoGestorFin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].jaImportado").value(false));

        // Gestor comum não importa FINANCEIRO_CONFIDENCIAL (403)
        mvc.perform(json(post("/api/documentos/importacao").session(sessaoGestorComum),
                        jsonMapper.writeValueAsString(Map.of(
                                "driveFileId", drvAmploId,
                                "categoriaId", categoriaId,
                                "confidencialidade", "FINANCEIRO_CONFIDENCIAL",
                                "restritoASubsistemas", false))))
                .andExpect(status().isForbidden());

        // Arquivo com compartilhamento amplo é bloqueado para classificação confidencial (422 acionável)
        mvc.perform(json(post("/api/documentos/importacao").session(sessaoGestorFin),
                        jsonMapper.writeValueAsString(Map.of(
                                "driveFileId", drvAmploId,
                                "categoriaId", categoriaId,
                                "confidencialidade", "FINANCEIRO_CONFIDENCIAL",
                                "restritoASubsistemas", false))))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.compartilhamentoIncompativel").value(true));

        // Após restringir na origem, importa com sucesso
        drive.ajustarCompartilhamento(drvAmploId, true, "PASTA_FINANCEIRO_RESTRITA");
        mvc.perform(json(post("/api/documentos/importacao").session(sessaoGestorFin),
                        jsonMapper.writeValueAsString(Map.of(
                                "driveFileId", drvAmploId,
                                "categoriaId", categoriaId,
                                "confidencialidade", "FINANCEIRO_CONFIDENCIAL",
                                "restritoASubsistemas", false))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.versoes", hasSize(1)));

        // Pasta passa a indicar jaImportado=true e nova tentativa retorna 409 Conflict
        mvc.perform(get("/api/documentos/drive/pasta").param("pastaId", "pasta-fin").session(sessaoCapitao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].jaImportado").value(true));

        mvc.perform(json(post("/api/documentos/importacao").session(sessaoCapitao),
                        jsonMapper.writeValueAsString(Map.of(
                                "driveFileId", drvAmploId,
                                "categoriaId", categoriaId,
                                "confidencialidade", "FINANCEIRO_CONFIDENCIAL",
                                "restritoASubsistemas", false))))
                .andExpect(status().isConflict());
    }

    private MockMultipartFile jsonPart(Map<String, Object> metadados) throws Exception {
        return new MockMultipartFile(
                "metadados",
                "",
                MediaType.APPLICATION_JSON_VALUE,
                jsonMapper.writeValueAsBytes(metadados));
    }
}
