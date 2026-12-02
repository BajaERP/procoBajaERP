package com.procobajaerp.backend.pessoas.controller;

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

import com.procobajaerp.backend.pessoas.domain.StatusDiario;
import com.procobajaerp.backend.pessoas.dto.AtualizarDiarioRequisicao;
import com.procobajaerp.backend.pessoas.dto.CriarDiarioRequisicao;
import com.procobajaerp.backend.pessoas.dto.DiarioAtividadeResposta;
import com.procobajaerp.backend.pessoas.dto.ItemHistoricoDiarioResposta;
import com.procobajaerp.backend.pessoas.dto.MotivoDiarioRequisicao;
import com.procobajaerp.backend.pessoas.dto.ValidarDiarioRequisicao;
import com.procobajaerp.backend.pessoas.service.DiarioAtividadeService;
import com.procobajaerp.backend.seguranca.UsuarioAutenticado;

@RestController
@RequestMapping("/api/pessoas/diarios")
public class DiarioAtividadeController {

    private final DiarioAtividadeService diarios;

    public DiarioAtividadeController(DiarioAtividadeService diarios) {
        this.diarios = diarios;
    }

    @GetMapping
    public List<DiarioAtividadeResposta> listar(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @RequestParam(required = false) Long usuarioId,
            @RequestParam(required = false) StatusDiario status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim) {
        return diarios.listar(sessao.getId(), usuarioId, status, inicio, fim);
    }

    @GetMapping("/{id}")
    public DiarioAtividadeResposta buscar(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long id) {
        return diarios.buscar(sessao.getId(), id);
    }

    @GetMapping("/{id}/historico")
    public List<ItemHistoricoDiarioResposta> listarHistorico(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long id) {
        return diarios.listarHistorico(sessao.getId(), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DiarioAtividadeResposta criar(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @Valid @RequestBody CriarDiarioRequisicao requisicao) {
        return diarios.criar(sessao.getId(), requisicao);
    }

    @PutMapping("/{id}")
    public DiarioAtividadeResposta atualizar(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long id,
            @Valid @RequestBody AtualizarDiarioRequisicao requisicao) {
        return diarios.atualizar(sessao.getId(), id, requisicao);
    }

    @PostMapping("/{id}/envio")
    public DiarioAtividadeResposta enviar(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long id) {
        return diarios.enviar(sessao.getId(), id);
    }

    @PostMapping("/{id}/validacao")
    public DiarioAtividadeResposta validar(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long id,
            @RequestBody(required = false) ValidarDiarioRequisicao requisicao) {
        return diarios.validar(sessao.getId(), id, requisicao);
    }

    @PostMapping("/{id}/devolucao")
    public DiarioAtividadeResposta devolver(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long id,
            @Valid @RequestBody MotivoDiarioRequisicao requisicao) {
        return diarios.devolver(sessao.getId(), id, requisicao);
    }

    @PostMapping("/{id}/reabertura")
    public DiarioAtividadeResposta reabrir(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long id,
            @Valid @RequestBody MotivoDiarioRequisicao requisicao) {
        return diarios.reabrir(sessao.getId(), id, requisicao);
    }
}
