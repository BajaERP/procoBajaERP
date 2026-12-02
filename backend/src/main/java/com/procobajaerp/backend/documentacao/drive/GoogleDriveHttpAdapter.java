package com.procobajaerp.backend.documentacao.drive;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.procobajaerp.backend.documentacao.domain.ConfidencialidadeDocumento;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Adaptador HTTP sobre a Google Drive REST API v3 com suporte a Shared Drives ({@code supportsAllDrives=true}).
 */
public class GoogleDriveHttpAdapter implements DriveArmazenamentoPort {

    private static final TypeReference<Map<String, Object>> MAPA_JSON = new TypeReference<>() {
    };

    private final RestClient restClient;
    private final DriveProperties props;
    private final JsonMapper jsonMapper;

    public GoogleDriveHttpAdapter(RestClient.Builder builder, DriveProperties props, JsonMapper jsonMapper) {
        this.restClient = builder.baseUrl(props.getBaseUrl()).build();
        this.props = props;
        this.jsonMapper = jsonMapper;
    }

    @Override
    public List<ArquivoDrive> listarArquivosPasta(String pastaId) {
        exigirConfiguracao();
        String pastaAlvo = (pastaId == null || pastaId.isBlank()) ? props.getPastaComumId() : pastaId.trim();
        if (pastaAlvo == null || pastaAlvo.isBlank()) {
            throw new DriveIndisponivelException("Pasta de destino no Google Drive não configurada.");
        }
        String query = "'" + pastaAlvo + "' in parents and trashed = false";
        String body = executar(() -> restClient.get()
                .uri(uri -> uri.path("/drive/v3/files")
                        .queryParam("q", query)
                        .queryParam("corpora", "drive")
                        .queryParam("driveId", props.getSharedDriveId())
                        .queryParam("supportsAllDrives", "true")
                        .queryParam("includeItemsFromAllDrives", "true")
                        .queryParam("fields", "files(id,name,mimeType,size,createdTime,trashed,parents)")
                        .build())
                .header(HttpHeaders.AUTHORIZATION, bearer())
                .retrieve()
                .body(String.class), false);

        Map<String, Object> json = lerMapa(body);
        List<Map<String, Object>> files = listaDeMapas(json.get("files"));
        List<ArquivoDrive> saida = new ArrayList<>(files.size());
        for (Map<String, Object> f : files) {
            saida.add(paraArquivoDrive(f, pastaAlvo));
        }
        return saida;
    }

    @Override
    public ArquivoDrive obterMetadados(String driveFileId) {
        exigirConfiguracao();
        String body = executar(() -> restClient.get()
                .uri(uri -> uri.path("/drive/v3/files/{id}")
                        .queryParam("supportsAllDrives", "true")
                        .queryParam("fields", "id,name,mimeType,size,createdTime,trashed,parents")
                        .build(driveFileId))
                .header(HttpHeaders.AUTHORIZATION, bearer())
                .retrieve()
                .body(String.class), false);

        return paraArquivoDrive(lerMapa(body), null);
    }

    @Override
    public VerificacaoCompartilhamentoDrive verificarCompartilhamento(
            String driveFileId,
            ConfidencialidadeDocumento classificacaoPretendida) {
        exigirConfiguracao();
        String body = executar(() -> restClient.get()
                .uri(uri -> uri.path("/drive/v3/files/{id}/permissions")
                        .queryParam("supportsAllDrives", "true")
                        .queryParam("fields", "permissions(id,type,role,domain,emailAddress)")
                        .build(driveFileId))
                .header(HttpHeaders.AUTHORIZATION, bearer())
                .retrieve()
                .body(String.class), false);

        Map<String, Object> json = lerMapa(body);
        List<Map<String, Object>> permissoes = listaDeMapas(json.get("permissions"));
        for (Map<String, Object> p : permissoes) {
            String tipo = texto(p.get("type"));
            if ("anyone".equalsIgnoreCase(tipo) || "domain".equalsIgnoreCase(tipo)) {
                if (classificacaoPretendida != ConfidencialidadeDocumento.COMUM) {
                    String escopo = "anyone".equalsIgnoreCase(tipo) ? "LINK_PUBLICO" : "DOMINIO_AMPLO";
                    return new VerificacaoCompartilhamentoDrive(
                            false,
                            escopo,
                            "O arquivo está compartilhado além do acesso confidencial pretendido ("
                                    + escopo + "). Restrinja o acesso no Drive antes de importar.");
                }
            }
        }
        return new VerificacaoCompartilhamentoDrive(true, "RESTRITO", null);
    }

    @Override
    public ResultadoEnvioDrive enviarArquivo(
            String nome,
            String mimeType,
            byte[] conteudo,
            ConfidencialidadeDocumento classificacao) {
        exigirConfiguracao();
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("name", nome);
        String pastaDestino = pastaParaClassificacao(classificacao);
        if (pastaDestino != null && !pastaDestino.isBlank()) {
            metadata.put("parents", List.of(pastaDestino));
        }

        MultiValueMap<String, Object> multipart = new LinkedMultiValueMap<>();
        HttpHeaders metaHeaders = new HttpHeaders();
        metaHeaders.setContentType(MediaType.APPLICATION_JSON);
        multipart.add("metadata", new HttpEntity<>(jsonMapper.writeValueAsString(metadata), metaHeaders));

        HttpHeaders fileHeaders = new HttpHeaders();
        fileHeaders.setContentType(parseMediaType(mimeType));
        fileHeaders.setContentDispositionFormData("file", nome);
        multipart.add("file", new HttpEntity<>(new ByteArrayResource(conteudo) {
            @Override
            public String getFilename() {
                return nome;
            }
        }, fileHeaders));

        String body = executar(() -> restClient.post()
                .uri(uri -> uri.path("/upload/drive/v3/files")
                        .queryParam("uploadType", "multipart")
                        .queryParam("supportsAllDrives", "true")
                        .queryParam("fields", "id,name,mimeType,size,createdTime,headRevisionId")
                        .build())
                .header(HttpHeaders.AUTHORIZATION, bearer())
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(multipart)
                .retrieve()
                .body(String.class), false);

        Map<String, Object> json = lerMapa(body);
        return new ResultadoEnvioDrive(
                texto(json.get("id")),
                texto(json.get("headRevisionId")),
                textoOuPadrao(json.get("mimeType"), mimeType),
                longOuPadrao(json.get("size"), (long) conteudo.length),
                instanteOuAgora(json.get("createdTime")));
    }

    @Override
    public VersaoDrive publicarNovaVersao(
            String driveFileId,
            String nome,
            String mimeType,
            byte[] conteudo,
            String rotuloVersao) {
        exigirConfiguracao();
        MediaType mediaType = parseMediaType(mimeType);
        String body = executar(() -> restClient.patch()
                .uri(uri -> uri.path("/upload/drive/v3/files/{id}")
                        .queryParam("uploadType", "media")
                        .queryParam("supportsAllDrives", "true")
                        .queryParam("fields", "id,name,mimeType,size,modifiedTime,headRevisionId")
                        .build(driveFileId))
                .header(HttpHeaders.AUTHORIZATION, bearer())
                .contentType(mediaType)
                .body(conteudo)
                .retrieve()
                .body(String.class), false);

        Map<String, Object> json = lerMapa(body);
        String revId = texto(json.get("headRevisionId"));
        return new VersaoDrive(
                revId,
                (rotuloVersao == null || rotuloVersao.isBlank()) ? revId : rotuloVersao,
                instanteOuAgora(json.get("modifiedTime")),
                longOuPadrao(json.get("size"), (long) conteudo.length),
                true);
    }

    @Override
    public List<VersaoDrive> listarVersoes(String driveFileId) {
        exigirConfiguracao();
        String body = executar(() -> restClient.get()
                .uri(uri -> uri.path("/drive/v3/files/{id}/revisions")
                        .queryParam("fields", "revisions(id,modifiedTime,size,keepForever,mimeType)")
                        .build(driveFileId))
                .header(HttpHeaders.AUTHORIZATION, bearer())
                .retrieve()
                .body(String.class), false);

        Map<String, Object> json = lerMapa(body);
        List<Map<String, Object>> revisions = listaDeMapas(json.get("revisions"));
        List<VersaoDrive> saida = new ArrayList<>(revisions.size());
        int indice = 1;
        for (Map<String, Object> r : revisions) {
            String revId = texto(r.get("id"));
            saida.add(new VersaoDrive(
                    revId,
                    "r" + indice++,
                    instanteOuNull(r.get("modifiedTime")),
                    longOuPadrao(r.get("size"), null),
                    true));
        }
        return saida;
    }

    @Override
    public ConteudoVersaoDrive baixarVersao(String driveFileId, String driveRevisionId) {
        exigirConfiguracao();
        ArquivoDrive meta = obterMetadados(driveFileId);
        byte[] bytes = executar(() -> {
            if (driveRevisionId == null || driveRevisionId.isBlank()) {
                return restClient.get()
                        .uri(uri -> uri.path("/drive/v3/files/{id}")
                                .queryParam("alt", "media")
                                .queryParam("supportsAllDrives", "true")
                                .build(driveFileId))
                        .header(HttpHeaders.AUTHORIZATION, bearer())
                        .retrieve()
                        .body(byte[].class);
            }
            return restClient.get()
                    .uri(uri -> uri.path("/drive/v3/files/{id}/revisions/{rev}")
                            .queryParam("alt", "media")
                            .build(driveFileId, driveRevisionId))
                    .header(HttpHeaders.AUTHORIZATION, bearer())
                    .retrieve()
                    .body(byte[].class);
        }, true);
        return new ConteudoVersaoDrive(meta.nome(), meta.mimeType(), bytes == null ? new byte[0] : bytes);
    }

    @Override
    public void enviarParaLixeira(String driveFileId) {
        atualizarLixeira(driveFileId, true);
    }

    @Override
    public void restaurarDaLixeira(String driveFileId) {
        atualizarLixeira(driveFileId, false);
    }

    private void atualizarLixeira(String driveFileId, boolean trashed) {
        exigirConfiguracao();
        String payload = "{\"trashed\":" + trashed + "}";
        executar(() -> restClient.patch()
                .uri(uri -> uri.path("/drive/v3/files/{id}")
                        .queryParam("supportsAllDrives", "true")
                        .build(driveFileId))
                .header(HttpHeaders.AUTHORIZATION, bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload.getBytes(StandardCharsets.UTF_8))
                .retrieve()
                .toBodilessEntity(), false);
    }

    private void exigirConfiguracao() {
        if (props.getTokenAcesso() == null || props.getTokenAcesso().isBlank()
                || props.getSharedDriveId() == null || props.getSharedDriveId().isBlank()) {
            throw new DriveIndisponivelException(
                    "Credenciais ou identificador do Drive compartilhado não configurados no servidor.");
        }
    }

    private String pastaParaClassificacao(ConfidencialidadeDocumento classificacao) {
        return switch (classificacao) {
            case COMUM -> props.getPastaComumId();
            case ADMIN_CONFIDENCIAL -> props.getPastaAdminConfidencialId();
            case FINANCEIRO_CONFIDENCIAL -> props.getPastaFinanceiroConfidencialId();
        };
    }

    private String bearer() {
        return "Bearer " + props.getTokenAcesso().trim();
    }

    private <T> T executar(java.util.function.Supplier<T> chamada, boolean tratarDownloadIndisponivel) {
        try {
            return chamada.get();
        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();
            if (tratarDownloadIndisponivel && (status == 404 || status == 410)) {
                throw new VersaoIndisponivelNoDriveException();
            }
            if (status == 401 || status == 403) {
                throw new DriveIndisponivelException(
                        "Credenciais ou permissões do Google Drive indisponíveis no servidor.");
            }
            throw new DriveIndisponivelException("Falha temporária na comunicação com o Google Drive.");
        } catch (RestClientException ex) {
            throw new DriveIndisponivelException("Falha temporária na comunicação com o Google Drive.");
        }
    }

    private Map<String, Object> lerMapa(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        return jsonMapper.readValue(json, MAPA_JSON);
    }

    private ArquivoDrive paraArquivoDrive(Map<String, Object> f, String pastaFallback) {
        String pasta = pastaFallback;
        if (f.get("parents") instanceof List<?> parents && !parents.isEmpty()) {
            pasta = String.valueOf(parents.getFirst());
        }
        return new ArquivoDrive(
                texto(f.get("id")),
                pasta,
                texto(f.get("name")),
                texto(f.get("mimeType")),
                longOuPadrao(f.get("size"), null),
                instanteOuNull(f.get("createdTime")),
                Boolean.TRUE.equals(f.get("trashed")));
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> listaDeMapas(Object bruto) {
        if (bruto instanceof List<?> lista) {
            List<Map<String, Object>> saida = new ArrayList<>(lista.size());
            for (Object item : lista) {
                if (item instanceof Map<?, ?> m) {
                    saida.add((Map<String, Object>) m);
                }
            }
            return saida;
        }
        return List.of();
    }

    private static String texto(Object valor) {
        return valor == null ? null : String.valueOf(valor);
    }

    private static String textoOuPadrao(Object valor, String padrao) {
        return valor == null ? padrao : String.valueOf(valor);
    }

    private static Long longOuPadrao(Object valor, Long padrao) {
        if (valor instanceof Number n) {
            return n.longValue();
        }
        if (valor instanceof String s && !s.isBlank()) {
            return Long.parseLong(s);
        }
        return padrao;
    }

    private static OffsetDateTime instanteOuNull(Object valor) {
        if (valor instanceof String s && !s.isBlank()) {
            return OffsetDateTime.parse(s);
        }
        return null;
    }

    private static OffsetDateTime instanteOuAgora(Object valor) {
        OffsetDateTime parsed = instanteOuNull(valor);
        return parsed == null ? OffsetDateTime.now() : parsed;
    }

    private static MediaType parseMediaType(String mimeType) {
        if (mimeType == null || mimeType.isBlank()) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
        return MediaType.parseMediaType(mimeType);
    }
}
