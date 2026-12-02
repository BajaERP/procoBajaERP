package com.procobajaerp.backend.documentacao.drive;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.procobajaerp.backend.documentacao.domain.ConfidencialidadeDocumento;

import tools.jackson.databind.json.JsonMapper;

class GoogleDriveHttpAdapterTest {

    private MockRestServiceServer servidor;
    private GoogleDriveHttpAdapter adaptador;

    @BeforeEach
    void configurar() {
        DriveProperties props = new DriveProperties();
        props.setModo("google");
        props.setBaseUrl("https://www.googleapis.com");
        props.setSharedDriveId("drive-baja-1");
        props.setPastaComumId("pasta-comum");
        props.setPastaAdminConfidencialId("pasta-admin");
        props.setPastaFinanceiroConfidencialId("pasta-fin");
        props.setTokenAcesso("token-secreto-teste");

        RestClient.Builder builder = RestClient.builder();
        servidor = MockRestServiceServer.bindTo(builder).build();
        adaptador = new GoogleDriveHttpAdapter(builder, props, JsonMapper.builder().build());
    }

    @Test
    void executaOperacoesDriveV3ComSharedDriveEAutorizacaoBearer() {
        servidor.expect(requestTo(Matchers.containsString("/drive/v3/files")))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer token-secreto-teste"))
                .andRespond(withSuccess("""
                        {
                          "files": [
                            {
                              "id": "gfile-1",
                              "name": "Estatuto.pdf",
                              "mimeType": "application/pdf",
                              "size": "1024",
                              "createdTime": "2026-10-01T10:00:00Z",
                              "trashed": false,
                              "parents": ["pasta-comum"]
                            }
                          ]
                        }""", MediaType.APPLICATION_JSON));

        List<DriveArmazenamentoPort.ArquivoDrive> lista = adaptador.listarArquivosPasta("pasta-comum");
        assertThat(lista).hasSize(1);
        assertThat(lista.getFirst().driveFileId()).isEqualTo("gfile-1");
        assertThat(lista.getFirst().nome()).isEqualTo("Estatuto.pdf");
        servidor.verify();
        servidor.reset();

        servidor.expect(requestTo(Matchers.containsString("/drive/v3/files/gfile-1/permissions")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"permissions":[{"id":"p1","type":"anyone","role":"reader"}]}""",
                        MediaType.APPLICATION_JSON));

        DriveArmazenamentoPort.VerificacaoCompartilhamentoDrive verif = adaptador.verificarCompartilhamento(
                "gfile-1", ConfidencialidadeDocumento.ADMIN_CONFIDENCIAL);
        assertThat(verif.compativel()).isFalse();
        assertThat(verif.escopoEfetivo()).isEqualTo("LINK_PUBLICO");
        servidor.verify();
        servidor.reset();

        servidor.expect(requestTo(Matchers.containsString("/upload/drive/v3/files?uploadType=multipart")))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {
                          "id": "gfile-2",
                          "name": "Planilha.pdf",
                          "mimeType": "application/pdf",
                          "size": "512",
                          "createdTime": "2026-10-02T12:00:00Z",
                          "headRevisionId": "grev-1"
                        }""", MediaType.APPLICATION_JSON));

        DriveArmazenamentoPort.ResultadoEnvioDrive enviado = adaptador.enviarArquivo(
                "Planilha.pdf",
                "application/pdf",
                "CONTEUDO".getBytes(StandardCharsets.UTF_8),
                ConfidencialidadeDocumento.FINANCEIRO_CONFIDENCIAL);
        assertThat(enviado.driveFileId()).isEqualTo("gfile-2");
        assertThat(enviado.driveRevisionId()).isEqualTo("grev-1");
        servidor.verify();
        servidor.reset();

        servidor.expect(requestTo(Matchers.containsString("/upload/drive/v3/files/gfile-2?uploadType=media")))
                .andExpect(method(HttpMethod.PATCH))
                .andRespond(withSuccess("""
                        {"id":"gfile-2","size":"900","modifiedTime":"2026-10-03T12:00:00Z","headRevisionId":"grev-2"}""",
                        MediaType.APPLICATION_JSON));

        DriveArmazenamentoPort.VersaoDrive novaVersao = adaptador.publicarNovaVersao(
                "gfile-2", "Planilha.pdf", "application/pdf", "NOVO".getBytes(StandardCharsets.UTF_8), "v2");
        assertThat(novaVersao.driveRevisionId()).isEqualTo("grev-2");
        assertThat(novaVersao.rotuloVersao()).isEqualTo("v2");
        servidor.verify();
        servidor.reset();

        servidor.expect(requestTo(Matchers.containsString("/drive/v3/files/gfile-2/revisions")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"revisions":[{"id":"grev-1","modifiedTime":"2026-10-02T12:00:00Z","size":"512"}]}""",
                        MediaType.APPLICATION_JSON));

        List<DriveArmazenamentoPort.VersaoDrive> versoes = adaptador.listarVersoes("gfile-2");
        assertThat(versoes).hasSize(1);
        servidor.verify();
        servidor.reset();

        servidor.expect(requestTo(Matchers.containsString("/drive/v3/files/gfile-2?supportsAllDrives=true")))
                .andExpect(method(HttpMethod.PATCH))
                .andRespond(withSuccess("{\"id\":\"gfile-2\",\"trashed\":true}", MediaType.APPLICATION_JSON));
        adaptador.enviarParaLixeira("gfile-2");
        servidor.verify();
        servidor.reset();

        servidor.expect(requestTo(Matchers.containsString("/drive/v3/files/gfile-2?supportsAllDrives=true")))
                .andExpect(method(HttpMethod.PATCH))
                .andRespond(withSuccess("{\"id\":\"gfile-2\",\"trashed\":false}", MediaType.APPLICATION_JSON));
        adaptador.restaurarDaLixeira("gfile-2");
        servidor.verify();
    }

    @Test
    void traduzErrosHttpEAmbienteNaoConfiguradoDeFormaSegura() {
        // Download de revisão ausente -> 410 VersaoIndisponivelNoDriveException
        servidor.expect(requestTo(Matchers.containsString("/drive/v3/files/gfile-1?supportsAllDrives=true")))
                .andRespond(withSuccess("{\"id\":\"gfile-1\",\"name\":\"Doc.pdf\",\"mimeType\":\"application/pdf\"}",
                        MediaType.APPLICATION_JSON));
        servidor.expect(requestTo(Matchers.containsString("/drive/v3/files/gfile-1/revisions/rev-antiga?alt=media")))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> adaptador.baixarVersao("gfile-1", "rev-antiga"))
                .isInstanceOf(VersaoIndisponivelNoDriveException.class);
        servidor.verify();
        servidor.reset();

        // 401 -> DriveIndisponivelException sem vazar token
        servidor.expect(requestTo(Matchers.containsString("/drive/v3/files/gfile-1")))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThatThrownBy(() -> adaptador.obterMetadados("gfile-1"))
                .isInstanceOf(DriveIndisponivelException.class)
                .hasMessageNotContaining("token-secreto-teste");
        servidor.verify();

        // Adaptador padrão não configurado responde 503 seguro
        DriveNaoConfiguradoAdapter naoConfigurado = new DriveNaoConfiguradoAdapter();
        assertThatThrownBy(() -> naoConfigurado.listarArquivosPasta(null))
                .isInstanceOf(DriveIndisponivelException.class);

        // Adaptador Google sem credenciais falha de forma segura antes de qualquer chamada HTTP
        DriveProperties propsVazio = new DriveProperties();
        GoogleDriveHttpAdapter semCredencial = new GoogleDriveHttpAdapter(
                RestClient.builder(), propsVazio, JsonMapper.builder().build());
        assertThatThrownBy(() -> semCredencial.obterMetadados("gfile-1"))
                .isInstanceOf(DriveIndisponivelException.class);
    }
}
