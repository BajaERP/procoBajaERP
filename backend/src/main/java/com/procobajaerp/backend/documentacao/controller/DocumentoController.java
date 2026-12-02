package com.procobajaerp.backend.documentacao.controller;

import java.nio.charset.StandardCharsets;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.procobajaerp.backend.documentacao.domain.ConfidencialidadeDocumento;
import com.procobajaerp.backend.documentacao.drive.DriveArmazenamentoPort;
import com.procobajaerp.backend.documentacao.dto.AlterarCategoriaDocumentoRequisicao;
import com.procobajaerp.backend.documentacao.dto.AtualizarSubsistemasDocumentoRequisicao;
import com.procobajaerp.backend.documentacao.dto.BibliotecaDocumentosResposta;
import com.procobajaerp.backend.documentacao.dto.CategoriaDocumentoResposta;
import com.procobajaerp.backend.documentacao.dto.DecidirExclusaoDocumentoRequisicao;
import com.procobajaerp.backend.documentacao.dto.DocumentoDetalheResposta;
import com.procobajaerp.backend.documentacao.dto.DocumentoResumoResposta;
import com.procobajaerp.backend.documentacao.dto.EnvioDocumentoMetadadosRequisicao;
import com.procobajaerp.backend.documentacao.dto.HistoricoOperacaoDocumentoResposta;
import com.procobajaerp.backend.documentacao.dto.ImportarDocumentoRequisicao;
import com.procobajaerp.backend.documentacao.dto.ItemPastaDriveResposta;
import com.procobajaerp.backend.documentacao.dto.OpcoesDocumentosResposta;
import com.procobajaerp.backend.documentacao.dto.PublicarVersaoDocumentoRequisicao;
import com.procobajaerp.backend.documentacao.dto.ReclassificarDocumentoRequisicao;
import com.procobajaerp.backend.documentacao.dto.SalvarCategoriaDocumentoRequisicao;
import com.procobajaerp.backend.documentacao.dto.SolicitacaoExclusaoDocumentoResposta;
import com.procobajaerp.backend.documentacao.dto.SolicitarExclusaoDocumentoRequisicao;
import com.procobajaerp.backend.documentacao.dto.VersaoDocumentoDisponibilidadeResposta;
import com.procobajaerp.backend.documentacao.service.CategoriaClassificacaoDocumentoService;
import com.procobajaerp.backend.documentacao.service.DocumentoConsultaService;
import com.procobajaerp.backend.documentacao.service.DocumentoEnvioImportacaoService;
import com.procobajaerp.backend.documentacao.service.DocumentoExclusaoService;
import com.procobajaerp.backend.documentacao.service.DocumentoVersaoService;
import com.procobajaerp.backend.seguranca.UsuarioAutenticado;

@RestController
@RequestMapping("/api/documentos")
public class DocumentoController {

    private final DocumentoConsultaService consulta;
    private final CategoriaClassificacaoDocumentoService categoriasClassificacao;
    private final DocumentoEnvioImportacaoService envioImportacao;
    private final DocumentoVersaoService versoes;
    private final DocumentoExclusaoService exclusoes;

    public DocumentoController(
            DocumentoConsultaService consulta,
            CategoriaClassificacaoDocumentoService categoriasClassificacao,
            DocumentoEnvioImportacaoService envioImportacao,
            DocumentoVersaoService versoes,
            DocumentoExclusaoService exclusoes) {
        this.consulta = consulta;
        this.categoriasClassificacao = categoriasClassificacao;
        this.envioImportacao = envioImportacao;
        this.versoes = versoes;
        this.exclusoes = exclusoes;
    }

    @GetMapping("/opcoes")
    public OpcoesDocumentosResposta opcoes(@AuthenticationPrincipal UsuarioAutenticado eu) {
        return consulta.opcoes(eu.getId());
    }

    @GetMapping
    public BibliotecaDocumentosResposta listar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @RequestParam(required = false) Long categoriaId,
            @RequestParam(required = false) ConfidencialidadeDocumento confidencialidade,
            @RequestParam(required = false) Boolean restritoASubsistemas,
            @RequestParam(required = false) Long subsistemaAssociadoId,
            @RequestParam(required = false) Long subsistemaAutorizadoId,
            @RequestParam(required = false) String busca,
            @RequestParam(defaultValue = "false") boolean incluirLixeira) {
        return consulta.consultarBiblioteca(
                eu.getId(),
                categoriaId,
                confidencialidade,
                restritoASubsistemas,
                subsistemaAssociadoId,
                subsistemaAutorizadoId,
                busca,
                incluirLixeira);
    }

    @GetMapping("/{id}")
    public DocumentoDetalheResposta buscar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id) {
        return consulta.buscarDetalhe(eu.getId(), id);
    }

    @GetMapping("/associacoes/subsistema/{subsistemaId}")
    public List<DocumentoResumoResposta> listarPorSubsistema(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long subsistemaId) {
        return consulta.listarPorSubsistema(eu.getId(), subsistemaId);
    }

    @GetMapping("/{id}/historico")
    public List<HistoricoOperacaoDocumentoResposta> listarHistorico(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id) {
        return consulta.listarHistorico(eu.getId(), id);
    }

    @GetMapping("/categorias")
    public List<CategoriaDocumentoResposta> listarCategorias(@AuthenticationPrincipal UsuarioAutenticado eu) {
        return categoriasClassificacao.listarCategorias(eu.getId());
    }

    @PostMapping("/categorias")
    @ResponseStatus(HttpStatus.CREATED)
    public CategoriaDocumentoResposta criarCategoria(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @Valid @RequestBody SalvarCategoriaDocumentoRequisicao requisicao) {
        return categoriasClassificacao.criarCategoria(eu.getId(), requisicao);
    }

    @PutMapping("/categorias/{categoriaId}")
    public CategoriaDocumentoResposta editarCategoria(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long categoriaId,
            @Valid @RequestBody SalvarCategoriaDocumentoRequisicao requisicao) {
        return categoriasClassificacao.editarCategoria(eu.getId(), categoriaId, requisicao);
    }

    @PutMapping("/{id}/categoria")
    public DocumentoDetalheResposta alterarCategoria(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id,
            @Valid @RequestBody AlterarCategoriaDocumentoRequisicao requisicao) {
        return categoriasClassificacao.alterarCategoria(eu.getId(), id, requisicao);
    }

    @PutMapping("/{id}/subsistemas")
    public DocumentoDetalheResposta atualizarSubsistemas(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id,
            @Valid @RequestBody AtualizarSubsistemasDocumentoRequisicao requisicao) {
        return categoriasClassificacao.atualizarSubsistemasAssociados(eu.getId(), id, requisicao);
    }

    @PutMapping("/{id}/classificacao")
    public DocumentoDetalheResposta reclassificar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id,
            @Valid @RequestBody ReclassificarDocumentoRequisicao requisicao) {
        return categoriasClassificacao.reclassificar(eu.getId(), id, requisicao);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentoDetalheResposta enviar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @RequestPart("arquivo") MultipartFile arquivo,
            @RequestPart("metadados") @Valid EnvioDocumentoMetadadosRequisicao metadados) {
        return envioImportacao.enviar(eu.getId(), arquivo, metadados);
    }

    @PostMapping(value = "/{id}/copia-revisada", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentoDetalheResposta criarCopiaRevisada(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id,
            @RequestPart("arquivo") MultipartFile arquivo,
            @RequestPart("metadados") @Valid EnvioDocumentoMetadadosRequisicao metadados) {
        return envioImportacao.criarCopiaRevisada(eu.getId(), id, arquivo, metadados);
    }

    @GetMapping("/drive/pasta")
    public List<ItemPastaDriveResposta> listarPastaDrive(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @RequestParam(required = false) String pastaId) {
        return envioImportacao.listarPastaDrive(eu.getId(), pastaId);
    }

    @PostMapping("/importacao")
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentoDetalheResposta importar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @Valid @RequestBody ImportarDocumentoRequisicao requisicao) {
        return envioImportacao.importar(eu.getId(), requisicao);
    }

    @PostMapping(value = "/{id}/versoes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentoDetalheResposta publicarNovaVersao(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id,
            @RequestPart("arquivo") MultipartFile arquivo,
            @RequestPart(value = "metadados", required = false) @Valid PublicarVersaoDocumentoRequisicao metadados) {
        return versoes.publicarNovaVersao(eu.getId(), id, arquivo, metadados);
    }

    @GetMapping("/{id}/versoes")
    public List<VersaoDocumentoDisponibilidadeResposta> listarVersoes(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id) {
        return versoes.listarVersoes(eu.getId(), id);
    }

    @GetMapping("/{id}/versoes/{versaoId}/download")
    public ResponseEntity<byte[]> baixarVersao(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id,
            @PathVariable Long versaoId,
            @RequestParam(defaultValue = "attachment") String disposicao) {
        return respostaConteudo(versoes.baixarVersao(eu.getId(), id, versaoId), disposicao);
    }

    @GetMapping("/{id}/conteudo")
    public ResponseEntity<byte[]> baixarConteudoAtual(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id,
            @RequestParam(defaultValue = "attachment") String disposicao) {
        return respostaConteudo(versoes.baixarConteudoAtual(eu.getId(), id), disposicao);
    }

    @PostMapping("/{id}/solicitacoes-exclusao")
    @ResponseStatus(HttpStatus.CREATED)
    public SolicitacaoExclusaoDocumentoResposta solicitarExclusao(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id,
            @Valid @RequestBody SolicitarExclusaoDocumentoRequisicao requisicao) {
        return exclusoes.solicitar(eu.getId(), id, requisicao);
    }

    @GetMapping("/{id}/solicitacoes-exclusao")
    public List<SolicitacaoExclusaoDocumentoResposta> listarSolicitacoesPorDocumento(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id) {
        return exclusoes.listarPorDocumento(eu.getId(), id);
    }

    @GetMapping("/solicitacoes-exclusao")
    public List<SolicitacaoExclusaoDocumentoResposta> listarSolicitacoes(
            @AuthenticationPrincipal UsuarioAutenticado eu) {
        return exclusoes.listarVisiveis(eu.getId());
    }

    @PostMapping("/solicitacoes-exclusao/{solicitacaoId}/decisao")
    public SolicitacaoExclusaoDocumentoResposta decidirExclusao(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long solicitacaoId,
            @Valid @RequestBody DecidirExclusaoDocumentoRequisicao requisicao) {
        return exclusoes.decidir(eu.getId(), solicitacaoId, requisicao);
    }

    @PostMapping("/solicitacoes-exclusao/{solicitacaoId}/tentar-execucao")
    public SolicitacaoExclusaoDocumentoResposta tentarExecucaoExclusao(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long solicitacaoId) {
        return exclusoes.tentarExecucao(eu.getId(), solicitacaoId);
    }

    @PostMapping("/{id}/restauracao")
    public DocumentoDetalheResposta restaurar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id) {
        return exclusoes.restaurar(eu.getId(), id);
    }

    private static ResponseEntity<byte[]> respostaConteudo(
            DriveArmazenamentoPort.ConteudoVersaoDrive conteudo,
            String disposicao) {
        ContentDisposition cd = ("inline".equalsIgnoreCase(disposicao)
                ? ContentDisposition.inline()
                : ContentDisposition.attachment())
                .filename(conteudo.nomeArquivo(), StandardCharsets.UTF_8)
                .build();
        MediaType mediaType = MediaType.parseMediaType(
                conteudo.mimeType() == null ? MediaType.APPLICATION_OCTET_STREAM_VALUE : conteudo.mimeType());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, cd.toString())
                .contentType(mediaType)
                .body(conteudo.bytes());
    }
}
