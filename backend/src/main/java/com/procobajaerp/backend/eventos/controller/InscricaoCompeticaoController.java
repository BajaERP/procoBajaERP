package com.procobajaerp.backend.eventos.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.procobajaerp.backend.eventos.dto.AtualizarInscricaoCompeticaoRequisicao;
import com.procobajaerp.backend.eventos.dto.CriarInscricaoCompeticaoRequisicao;
import com.procobajaerp.backend.eventos.dto.InscricaoCompeticaoResposta;
import com.procobajaerp.backend.eventos.service.InscricaoCompeticaoService;
import com.procobajaerp.backend.seguranca.UsuarioAutenticado;

@RestController
@RequestMapping("/api/eventos/{eventoId}/inscricoes")
public class InscricaoCompeticaoController {

    private final InscricaoCompeticaoService inscricoes;

    public InscricaoCompeticaoController(InscricaoCompeticaoService inscricoes) {
        this.inscricoes = inscricoes;
    }

    @GetMapping
    public List<InscricaoCompeticaoResposta> listar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long eventoId) {
        return inscricoes.listar(eu.getId(), eventoId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InscricaoCompeticaoResposta inscrever(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long eventoId,
            @RequestBody(required = false) @Valid CriarInscricaoCompeticaoRequisicao requisicao) {
        return inscricoes.inscrever(eu.getId(), eventoId, requisicao);
    }

    @PutMapping("/{inscricaoId}")
    public InscricaoCompeticaoResposta atualizar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long eventoId,
            @PathVariable Long inscricaoId,
            @Valid @RequestBody AtualizarInscricaoCompeticaoRequisicao requisicao) {
        return inscricoes.atualizar(eu.getId(), eventoId, inscricaoId, requisicao);
    }

    @DeleteMapping("/minha")
    public InscricaoCompeticaoResposta cancelarMinha(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long eventoId) {
        return inscricoes.cancelarMinha(eu.getId(), eventoId);
    }
}
