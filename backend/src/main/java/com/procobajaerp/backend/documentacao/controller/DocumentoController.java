package com.procobajaerp.backend.documentacao.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.procobajaerp.backend.documentacao.domain.ConfidencialidadeDocumento;
import com.procobajaerp.backend.documentacao.dto.AlterarCategoriaDocumentoRequisicao;
import com.procobajaerp.backend.documentacao.dto.AtualizarSubsistemasDocumentoRequisicao;
import com.procobajaerp.backend.documentacao.dto.BibliotecaDocumentosResposta;
import com.procobajaerp.backend.documentacao.dto.CategoriaDocumentoResposta;
import com.procobajaerp.backend.documentacao.dto.DocumentoDetalheResposta;
import com.procobajaerp.backend.documentacao.dto.DocumentoResumoResposta;
import com.procobajaerp.backend.documentacao.dto.HistoricoOperacaoDocumentoResposta;
import com.procobajaerp.backend.documentacao.dto.OpcoesDocumentosResposta;
import com.procobajaerp.backend.documentacao.dto.ReclassificarDocumentoRequisicao;
import com.procobajaerp.backend.documentacao.dto.SalvarCategoriaDocumentoRequisicao;
import com.procobajaerp.backend.documentacao.service.CategoriaClassificacaoDocumentoService;
import com.procobajaerp.backend.documentacao.service.DocumentoConsultaService;
import com.procobajaerp.backend.seguranca.UsuarioAutenticado;

@RestController
@RequestMapping("/api/documentos")
public class DocumentoController {

    private final DocumentoConsultaService consulta;
    private final CategoriaClassificacaoDocumentoService categoriasClassificacao;

    public DocumentoController(
            DocumentoConsultaService consulta,
            CategoriaClassificacaoDocumentoService categoriasClassificacao) {
        this.consulta = consulta;
        this.categoriasClassificacao = categoriasClassificacao;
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
}
