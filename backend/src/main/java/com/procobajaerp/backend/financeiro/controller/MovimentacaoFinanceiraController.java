package com.procobajaerp.backend.financeiro.controller;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.format.annotation.DateTimeFormat;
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

import com.procobajaerp.backend.financeiro.domain.OrigemMovimentacao;
import com.procobajaerp.backend.financeiro.domain.SituacaoMovimentacao;
import com.procobajaerp.backend.financeiro.domain.TipoMovimentacao;
import com.procobajaerp.backend.financeiro.dto.CancelarRegistroFinanceiroRequisicao;
import com.procobajaerp.backend.financeiro.dto.CriarMovimentacaoRequisicao;
import com.procobajaerp.backend.financeiro.dto.MovimentacaoResposta;
import com.procobajaerp.backend.financeiro.service.CaixaFinanceiroService;
import com.procobajaerp.backend.seguranca.UsuarioAutenticado;

@RestController
@RequestMapping("/api/financeiro/movimentacoes")
public class MovimentacaoFinanceiraController {

    private final CaixaFinanceiroService caixa;

    public MovimentacaoFinanceiraController(CaixaFinanceiroService caixa) {
        this.caixa = caixa;
    }

    @GetMapping
    public List<MovimentacaoResposta> listar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @RequestParam(required = false) TipoMovimentacao tipo,
            @RequestParam(required = false) SituacaoMovimentacao situacao,
            @RequestParam(required = false) OrigemMovimentacao origem,
            @RequestParam(required = false) Long categoriaId,
            @RequestParam(required = false) Long eventoId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim) {
        return caixa.listarMovimentacoes(eu.getId(), tipo, situacao, origem, categoriaId, eventoId, inicio, fim);
    }

    @GetMapping("/{id}")
    public MovimentacaoResposta buscar(@AuthenticationPrincipal UsuarioAutenticado eu, @PathVariable Long id) {
        return caixa.buscarMovimentacao(eu.getId(), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MovimentacaoResposta registrar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @Valid @RequestBody CriarMovimentacaoRequisicao dados) {
        return caixa.registrarMovimentacaoAvulsa(eu.getId(), dados);
    }

    @PostMapping("/{id}/cancelamento")
    public MovimentacaoResposta cancelar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id,
            @Valid @RequestBody CancelarRegistroFinanceiroRequisicao dados) {
        return caixa.cancelarMovimentacao(eu.getId(), id, dados);
    }
}
