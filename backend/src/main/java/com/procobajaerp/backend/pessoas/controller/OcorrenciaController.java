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

import com.procobajaerp.backend.pessoas.dto.CriarRegistroDisciplinarRequisicao;
import com.procobajaerp.backend.pessoas.dto.EncerrarOcorrenciaRequisicao;
import com.procobajaerp.backend.pessoas.dto.OcorrenciaEncaminhadaResposta;
import com.procobajaerp.backend.pessoas.dto.OcorrenciaResposta;
import com.procobajaerp.backend.pessoas.service.OcorrenciaService;
import com.procobajaerp.backend.seguranca.UsuarioAutenticado;

@RestController
@RequestMapping("/api/pessoas/ocorrencias")
public class OcorrenciaController {

    private final OcorrenciaService ocorrencias;

    public OcorrenciaController(OcorrenciaService ocorrencias) {
        this.ocorrencias = ocorrencias;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OcorrenciaEncaminhadaResposta encaminhar(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @Valid @RequestBody CriarRegistroDisciplinarRequisicao requisicao) {
        return ocorrencias.encaminhar(sessao.getId(), requisicao);
    }

    @GetMapping
    public List<OcorrenciaResposta> listar(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @RequestParam(required = false) Long usuarioId,
            @RequestParam(required = false) Boolean encerrada) {
        return ocorrencias.listar(sessao.getId(), usuarioId, encerrada);
    }

    @GetMapping("/{id}")
    public OcorrenciaResposta buscar(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long id) {
        return ocorrencias.buscar(sessao.getId(), id);
    }

    @PostMapping("/{id}/encerramento")
    public OcorrenciaResposta encerrar(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long id,
            @Valid @RequestBody EncerrarOcorrenciaRequisicao requisicao) {
        return ocorrencias.encerrar(sessao.getId(), id, requisicao);
    }
}
