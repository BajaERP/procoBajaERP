package com.procobajaerp.backend.pessoas.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.procobajaerp.backend.pessoas.domain.SituacaoAdvertencia;
import com.procobajaerp.backend.pessoas.dto.AdvertenciaResposta;
import com.procobajaerp.backend.pessoas.dto.ComunicarAdvertenciaRequisicao;
import com.procobajaerp.backend.pessoas.dto.EmitirAdvertenciaRequisicao;
import com.procobajaerp.backend.pessoas.dto.RevogarAdvertenciaRequisicao;
import com.procobajaerp.backend.pessoas.service.AdvertenciaService;
import com.procobajaerp.backend.seguranca.UsuarioAutenticado;

@RestController
@RequestMapping("/api/pessoas/advertencias")
public class AdvertenciaController {

    private final AdvertenciaService advertencias;

    public AdvertenciaController(AdvertenciaService advertencias) {
        this.advertencias = advertencias;
    }

    @GetMapping
    public List<AdvertenciaResposta> listar(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @RequestParam(required = false) Long usuarioId,
            @RequestParam(required = false) SituacaoAdvertencia situacao) {
        return advertencias.listar(sessao.getId(), usuarioId, situacao);
    }

    @GetMapping("/{id}")
    public AdvertenciaResposta buscar(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long id) {
        return advertencias.buscar(sessao.getId(), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AdvertenciaResposta emitir(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @Valid @RequestBody EmitirAdvertenciaRequisicao requisicao) {
        return advertencias.emitir(sessao.getId(), requisicao);
    }

    @PostMapping("/{id}/comunicacao")
    public AdvertenciaResposta comunicar(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long id,
            @Valid @RequestBody ComunicarAdvertenciaRequisicao requisicao) {
        return advertencias.comunicar(sessao.getId(), id, requisicao);
    }

    @PostMapping("/{id}/ciencia")
    public AdvertenciaResposta registrarCiencia(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long id) {
        return advertencias.registrarCiencia(sessao.getId(), id);
    }

    @PostMapping("/{id}/revogacao")
    public AdvertenciaResposta revogar(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long id,
            @Valid @RequestBody RevogarAdvertenciaRequisicao requisicao) {
        return advertencias.revogar(sessao.getId(), id, requisicao);
    }
}
