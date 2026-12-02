package com.procobajaerp.backend.governanca.controller;

import java.time.OffsetDateTime;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.format.annotation.DateTimeFormat;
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

import com.procobajaerp.backend.governanca.domain.SituacaoVigencia;
import com.procobajaerp.backend.governanca.dto.AcompanhamentoVersaoResposta;
import com.procobajaerp.backend.governanca.dto.AtualizarRascunhoGovernancaRequisicao;
import com.procobajaerp.backend.governanca.dto.ComprovanteAceiteResposta;
import com.procobajaerp.backend.governanca.dto.CriarDocumentoGovernancaRequisicao;
import com.procobajaerp.backend.governanca.dto.CriarRascunhoGovernancaRequisicao;
import com.procobajaerp.backend.governanca.dto.DocumentoGovernancaDetalhe;
import com.procobajaerp.backend.governanca.dto.DocumentoGovernancaResumo;
import com.procobajaerp.backend.governanca.dto.MinhasPendenciasGovernancaResposta;
import com.procobajaerp.backend.governanca.dto.MotivoGovernancaRequisicao;
import com.procobajaerp.backend.governanca.dto.OpcoesGovernancaResposta;
import com.procobajaerp.backend.governanca.dto.PublicarVersaoRequisicao;
import com.procobajaerp.backend.governanca.dto.VersaoGovernancaDetalhe;
import com.procobajaerp.backend.governanca.service.AceiteGovernancaService;
import com.procobajaerp.backend.governanca.service.GovernancaConsultaService;
import com.procobajaerp.backend.governanca.service.GovernancaEscritaService;
import com.procobajaerp.backend.seguranca.UsuarioAutenticado;

@RestController
@RequestMapping("/api/governanca")
public class GovernancaController {

    private final GovernancaConsultaService consultas;
    private final GovernancaEscritaService escrita;
    private final AceiteGovernancaService aceites;

    public GovernancaController(GovernancaConsultaService consultas,
            GovernancaEscritaService escrita,
            AceiteGovernancaService aceites) {
        this.consultas = consultas;
        this.escrita = escrita;
        this.aceites = aceites;
    }

    @GetMapping("/opcoes")
    public OpcoesGovernancaResposta opcoes(@AuthenticationPrincipal UsuarioAutenticado sessao) {
        return consultas.opcoes(sessao.getId());
    }

    @GetMapping("/documentos")
    public List<DocumentoGovernancaResumo> listarDocumentos(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @RequestParam(required = false) String busca,
            @RequestParam(required = false) String tipo,
            @RequestParam(required = false) SituacaoVigencia situacao,
            @RequestParam(required = false) Boolean incluirRascunhos) {
        return consultas.listarDocumentos(sessao.getId(), busca, tipo, situacao, incluirRascunhos);
    }

    @GetMapping("/documentos/{id}")
    public DocumentoGovernancaDetalhe buscarDocumento(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long id) {
        return consultas.buscarDocumento(sessao.getId(), id);
    }

    @GetMapping("/documentos/{id}/vigente")
    public VersaoGovernancaDetalhe buscarVigente(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime em) {
        return consultas.buscarVigente(sessao.getId(), id, em);
    }

    @GetMapping("/versoes/{id}")
    public VersaoGovernancaDetalhe buscarVersao(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long id) {
        return consultas.buscarVersao(sessao.getId(), id);
    }

    @PostMapping("/documentos")
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentoGovernancaDetalhe criarDocumento(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @Valid @RequestBody CriarDocumentoGovernancaRequisicao requisicao) {
        return escrita.criarDocumento(sessao.getId(), requisicao);
    }

    @PostMapping("/documentos/{id}/rascunhos")
    @ResponseStatus(HttpStatus.CREATED)
    public VersaoGovernancaDetalhe criarRascunho(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long id,
            @RequestBody(required = false) CriarRascunhoGovernancaRequisicao requisicao) {
        return escrita.criarRascunho(sessao.getId(), id, requisicao);
    }

    @PutMapping("/versoes/{id}")
    public VersaoGovernancaDetalhe atualizarRascunho(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long id,
            @Valid @RequestBody AtualizarRascunhoGovernancaRequisicao requisicao) {
        return escrita.atualizarRascunho(sessao.getId(), id, requisicao);
    }

    @PostMapping("/versoes/{id}/pronta")
    public VersaoGovernancaDetalhe marcarPronta(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long id) {
        return escrita.marcarPronta(sessao.getId(), id);
    }

    @PostMapping("/versoes/{id}/publicacao")
    public VersaoGovernancaDetalhe publicar(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long id,
            @RequestBody(required = false) PublicarVersaoRequisicao requisicao) {
        return escrita.publicar(sessao.getId(), id, requisicao);
    }

    @PostMapping("/versoes/{id}/encerramento")
    public VersaoGovernancaDetalhe encerrar(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long id,
            @Valid @RequestBody MotivoGovernancaRequisicao requisicao) {
        return escrita.encerrar(sessao.getId(), id, requisicao);
    }

    @PostMapping("/versoes/{id}/cancelamento")
    public VersaoGovernancaDetalhe cancelar(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long id,
            @Valid @RequestBody MotivoGovernancaRequisicao requisicao) {
        return escrita.cancelar(sessao.getId(), id, requisicao);
    }

    @PostMapping("/versoes/{id}/ciencia")
    public ComprovanteAceiteResposta registrarCiencia(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long id) {
        return aceites.registrarCiencia(sessao.getId(), id);
    }

    @PostMapping("/versoes/{id}/aceite")
    public ComprovanteAceiteResposta registrarAceite(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long id) {
        return aceites.registrarAceite(sessao.getId(), id);
    }

    @GetMapping("/versoes/{id}/comprovante")
    public ComprovanteAceiteResposta consultarComprovante(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long id) {
        return aceites.consultarComprovante(sessao.getId(), id);
    }

    @GetMapping("/minhas-pendencias")
    public MinhasPendenciasGovernancaResposta minhasPendencias(
            @AuthenticationPrincipal UsuarioAutenticado sessao) {
        return aceites.minhasPendencias(sessao.getId());
    }

    @GetMapping("/meus-aceites")
    public List<ComprovanteAceiteResposta> meusAceites(
            @AuthenticationPrincipal UsuarioAutenticado sessao) {
        return aceites.meusAceites(sessao.getId());
    }

    @GetMapping("/versoes/{id}/acompanhamento")
    public AcompanhamentoVersaoResposta acompanharVersao(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long id) {
        return aceites.acompanharVersao(sessao.getId(), id);
    }
}
