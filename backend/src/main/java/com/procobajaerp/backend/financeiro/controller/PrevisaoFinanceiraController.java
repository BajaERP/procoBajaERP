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

import com.procobajaerp.backend.financeiro.domain.SituacaoPrevisaoFinanceira;
import com.procobajaerp.backend.financeiro.domain.TipoMovimentacao;
import com.procobajaerp.backend.financeiro.dto.CancelarRegistroFinanceiroRequisicao;
import com.procobajaerp.backend.financeiro.dto.CriarPrevisaoRequisicao;
import com.procobajaerp.backend.financeiro.dto.PrevisaoResposta;
import com.procobajaerp.backend.financeiro.dto.RealizarPrevisaoRequisicao;
import com.procobajaerp.backend.financeiro.service.CaixaFinanceiroService;
import com.procobajaerp.backend.seguranca.UsuarioAutenticado;

@RestController
@RequestMapping("/api/financeiro/previsoes")
public class PrevisaoFinanceiraController {

    private final CaixaFinanceiroService caixa;

    public PrevisaoFinanceiraController(CaixaFinanceiroService caixa) {
        this.caixa = caixa;
    }

    @GetMapping
    public List<PrevisaoResposta> listar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @RequestParam(required = false) TipoMovimentacao tipo,
            @RequestParam(required = false) SituacaoPrevisaoFinanceira situacao,
            @RequestParam(required = false) Long categoriaId,
            @RequestParam(required = false) Long eventoId,
            @RequestParam(required = false) Boolean somenteVinculadasACompra,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim) {
        return caixa.listarPrevisoes(eu.getId(), tipo, situacao, categoriaId, eventoId, somenteVinculadasACompra,
                inicio, fim);
    }

    @GetMapping("/{id}")
    public PrevisaoResposta buscar(@AuthenticationPrincipal UsuarioAutenticado eu, @PathVariable Long id) {
        return caixa.buscarPrevisao(eu.getId(), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PrevisaoResposta criar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @Valid @RequestBody CriarPrevisaoRequisicao dados) {
        return caixa.criarPrevisaoAvulsa(eu.getId(), dados);
    }

    @PostMapping("/{id}/realizacao")
    public PrevisaoResposta realizar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id,
            @Valid @RequestBody RealizarPrevisaoRequisicao dados) {
        return caixa.realizarPrevisaoAvulsa(eu.getId(), id, dados);
    }

    @PostMapping("/{id}/cancelamento")
    public PrevisaoResposta cancelar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id,
            @Valid @RequestBody CancelarRegistroFinanceiroRequisicao dados) {
        return caixa.cancelarPrevisaoAvulsa(eu.getId(), id, dados);
    }
}
