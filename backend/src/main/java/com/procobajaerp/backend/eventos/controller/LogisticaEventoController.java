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

import com.procobajaerp.backend.eventos.dto.DelegarResponsaveisLogisticaRequisicao;
import com.procobajaerp.backend.eventos.dto.EventoDetalheResposta;
import com.procobajaerp.backend.eventos.dto.LogisticaEventoResposta;
import com.procobajaerp.backend.eventos.dto.SalvarLogisticaEventoRequisicao;
import com.procobajaerp.backend.eventos.service.EventoService;
import com.procobajaerp.backend.eventos.service.LogisticaEventoService;
import com.procobajaerp.backend.seguranca.UsuarioAutenticado;

@RestController
@RequestMapping("/api/eventos/{eventoId}/logistica")
public class LogisticaEventoController {

    private final LogisticaEventoService logisticas;
    private final EventoService eventos;

    public LogisticaEventoController(LogisticaEventoService logisticas, EventoService eventos) {
        this.logisticas = logisticas;
        this.eventos = eventos;
    }

    @GetMapping
    public List<LogisticaEventoResposta> listar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long eventoId) {
        return logisticas.listar(eu.getId(), eventoId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LogisticaEventoResposta criar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long eventoId,
            @Valid @RequestBody SalvarLogisticaEventoRequisicao requisicao) {
        return logisticas.criar(eu.getId(), eventoId, requisicao);
    }

    @PutMapping("/{logisticaId}")
    public LogisticaEventoResposta editar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long eventoId,
            @PathVariable Long logisticaId,
            @Valid @RequestBody SalvarLogisticaEventoRequisicao requisicao) {
        return logisticas.editar(eu.getId(), eventoId, logisticaId, requisicao);
    }

    @DeleteMapping("/{logisticaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remover(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long eventoId,
            @PathVariable Long logisticaId) {
        logisticas.remover(eu.getId(), eventoId, logisticaId);
    }

    @PutMapping("/responsaveis")
    public EventoDetalheResposta delegarResponsaveis(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long eventoId,
            @Valid @RequestBody DelegarResponsaveisLogisticaRequisicao requisicao) {
        return eventos.designarResponsaveisLogistica(eu.getId(), eventoId, requisicao);
    }
}
