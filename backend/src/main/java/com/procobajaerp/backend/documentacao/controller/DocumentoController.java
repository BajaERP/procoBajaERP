package com.procobajaerp.backend.documentacao.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.procobajaerp.backend.documentacao.domain.ConfidencialidadeDocumento;
import com.procobajaerp.backend.documentacao.dto.BibliotecaDocumentosResposta;
import com.procobajaerp.backend.documentacao.dto.DocumentoDetalheResposta;
import com.procobajaerp.backend.documentacao.dto.DocumentoResumoResposta;
import com.procobajaerp.backend.documentacao.dto.HistoricoOperacaoDocumentoResposta;
import com.procobajaerp.backend.documentacao.dto.OpcoesDocumentosResposta;
import com.procobajaerp.backend.documentacao.service.DocumentoConsultaService;
import com.procobajaerp.backend.seguranca.UsuarioAutenticado;

@RestController
@RequestMapping("/api/documentos")
public class DocumentoController {

    private final DocumentoConsultaService consulta;

    public DocumentoController(DocumentoConsultaService consulta) {
        this.consulta = consulta;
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
}
