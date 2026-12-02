package com.procobajaerp.backend.governanca.controller;

import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.procobajaerp.backend.governanca.domain.SituacaoVigencia;
import com.procobajaerp.backend.governanca.dto.DocumentoGovernancaDetalhe;
import com.procobajaerp.backend.governanca.dto.DocumentoGovernancaResumo;
import com.procobajaerp.backend.governanca.dto.OpcoesGovernancaResposta;
import com.procobajaerp.backend.governanca.dto.VersaoGovernancaDetalhe;
import com.procobajaerp.backend.governanca.service.GovernancaConsultaService;
import com.procobajaerp.backend.seguranca.UsuarioAutenticado;

@RestController
@RequestMapping("/api/governanca")
public class GovernancaController {

    private final GovernancaConsultaService consultas;

    public GovernancaController(GovernancaConsultaService consultas) {
        this.consultas = consultas;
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
}
