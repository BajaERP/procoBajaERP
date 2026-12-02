package com.procobajaerp.backend.eventos.controller;

import java.time.LocalDate;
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

import com.procobajaerp.backend.eventos.domain.TipoEvento;
import com.procobajaerp.backend.eventos.dto.AgendaEventosResposta;
import com.procobajaerp.backend.eventos.dto.CancelarEventoRequisicao;
import com.procobajaerp.backend.eventos.dto.DesignarResponsaveisChamadaRequisicao;
import com.procobajaerp.backend.eventos.dto.EventoDetalheResposta;
import com.procobajaerp.backend.eventos.dto.HistoricoRemarcacaoEventoResposta;
import com.procobajaerp.backend.eventos.dto.OpcoesEventosResposta;
import com.procobajaerp.backend.eventos.dto.RemarcarEventoRequisicao;
import com.procobajaerp.backend.eventos.dto.SalvarEventoRequisicao;
import com.procobajaerp.backend.eventos.service.EventoService;
import com.procobajaerp.backend.seguranca.UsuarioAutenticado;

@RestController
@RequestMapping("/api/eventos")
public class EventoController {

    private final EventoService eventos;

    public EventoController(EventoService eventos) {
        this.eventos = eventos;
    }

    @GetMapping("/opcoes")
    public OpcoesEventosResposta opcoes(@AuthenticationPrincipal UsuarioAutenticado eu) {
        return eventos.opcoes(eu.getId());
    }

    @GetMapping
    public AgendaEventosResposta listar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @RequestParam(required = false) TipoEvento tipo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @RequestParam(required = false) Long subsistemaId,
            @RequestParam(defaultValue = "false") boolean incluirCancelados,
            @RequestParam(defaultValue = "false") boolean apenasProximos,
            @RequestParam(required = false) String busca) {
        return eventos.listar(eu.getId(), tipo, inicio, fim, subsistemaId, incluirCancelados, apenasProximos, busca);
    }

    @GetMapping("/{id}")
    public EventoDetalheResposta buscar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id) {
        return eventos.buscar(eu.getId(), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EventoDetalheResposta criar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @Valid @RequestBody SalvarEventoRequisicao requisicao) {
        return eventos.criar(eu.getId(), requisicao);
    }

    @PutMapping("/{id}")
    public EventoDetalheResposta editar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id,
            @Valid @RequestBody SalvarEventoRequisicao requisicao) {
        return eventos.editar(eu.getId(), id, requisicao);
    }

    @PutMapping("/{id}/responsavel-chamada")
    public EventoDetalheResposta designarResponsaveisChamada(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id,
            @Valid @RequestBody DesignarResponsaveisChamadaRequisicao requisicao) {
        return eventos.designarResponsaveisChamada(eu.getId(), id, requisicao);
    }

    @PostMapping("/{id}/remarcacao")
    public EventoDetalheResposta remarcar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id,
            @Valid @RequestBody RemarcarEventoRequisicao requisicao) {
        return eventos.remarcar(eu.getId(), id, requisicao);
    }

    @GetMapping("/{id}/remarcacoes")
    public List<HistoricoRemarcacaoEventoResposta> listarRemarcacoes(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id) {
        return eventos.listarRemarcacoes(eu.getId(), id);
    }

    @PostMapping("/{id}/cancelamento")
    public EventoDetalheResposta cancelar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id,
            @Valid @RequestBody CancelarEventoRequisicao requisicao) {
        return eventos.cancelar(eu.getId(), id, requisicao);
    }
}
