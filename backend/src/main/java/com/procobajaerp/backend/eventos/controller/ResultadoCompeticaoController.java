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

import com.procobajaerp.backend.eventos.dto.ResultadoCompeticaoResposta;
import com.procobajaerp.backend.eventos.dto.SalvarResultadoCompeticaoRequisicao;
import com.procobajaerp.backend.eventos.service.ResultadoCompeticaoService;
import com.procobajaerp.backend.seguranca.UsuarioAutenticado;

@RestController
@RequestMapping("/api/eventos/{eventoId}/resultados")
public class ResultadoCompeticaoController {

    private final ResultadoCompeticaoService resultados;

    public ResultadoCompeticaoController(ResultadoCompeticaoService resultados) {
        this.resultados = resultados;
    }

    @GetMapping
    public List<ResultadoCompeticaoResposta> listar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long eventoId) {
        return resultados.listar(eu.getId(), eventoId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResultadoCompeticaoResposta criar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long eventoId,
            @Valid @RequestBody SalvarResultadoCompeticaoRequisicao requisicao) {
        return resultados.criar(eu.getId(), eventoId, requisicao);
    }

    @PutMapping("/{resultadoId}")
    public ResultadoCompeticaoResposta editar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long eventoId,
            @PathVariable Long resultadoId,
            @Valid @RequestBody SalvarResultadoCompeticaoRequisicao requisicao) {
        return resultados.editar(eu.getId(), eventoId, resultadoId, requisicao);
    }

    @DeleteMapping("/{resultadoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remover(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long eventoId,
            @PathVariable Long resultadoId) {
        resultados.remover(eu.getId(), eventoId, resultadoId);
    }
}
