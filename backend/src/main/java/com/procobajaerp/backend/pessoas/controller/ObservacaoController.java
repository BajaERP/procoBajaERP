package com.procobajaerp.backend.pessoas.controller;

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

import com.procobajaerp.backend.pessoas.dto.AtualizarObservacaoRequisicao;
import com.procobajaerp.backend.pessoas.dto.CriarRegistroDisciplinarRequisicao;
import com.procobajaerp.backend.pessoas.dto.ItemHistoricoObservacaoResposta;
import com.procobajaerp.backend.pessoas.dto.ObservacaoResposta;
import com.procobajaerp.backend.pessoas.service.ObservacaoService;
import com.procobajaerp.backend.seguranca.UsuarioAutenticado;

@RestController
@RequestMapping("/api/pessoas/observacoes")
public class ObservacaoController {

    private final ObservacaoService observacoes;

    public ObservacaoController(ObservacaoService observacoes) {
        this.observacoes = observacoes;
    }

    @GetMapping
    public List<ObservacaoResposta> listar(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @RequestParam(required = false) Long usuarioId,
            @RequestParam(required = false) Long subsistemaId) {
        return observacoes.listar(sessao.getId(), usuarioId, subsistemaId);
    }

    @GetMapping("/{id}")
    public ObservacaoResposta buscar(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long id) {
        return observacoes.buscar(sessao.getId(), id);
    }

    @GetMapping("/{id}/historico")
    public List<ItemHistoricoObservacaoResposta> listarHistorico(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long id) {
        return observacoes.listarHistorico(sessao.getId(), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ObservacaoResposta criar(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @Valid @RequestBody CriarRegistroDisciplinarRequisicao requisicao) {
        return observacoes.criar(sessao.getId(), requisicao);
    }

    @PutMapping("/{id}")
    public ObservacaoResposta corrigir(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long id,
            @Valid @RequestBody AtualizarObservacaoRequisicao requisicao) {
        return observacoes.corrigir(sessao.getId(), id, requisicao);
    }
}
