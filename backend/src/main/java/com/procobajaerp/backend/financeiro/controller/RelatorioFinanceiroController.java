package com.procobajaerp.backend.financeiro.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.procobajaerp.backend.financeiro.dto.RegistrosFinanceirosEventoResposta;
import com.procobajaerp.backend.financeiro.dto.RelatorioGastosResposta;
import com.procobajaerp.backend.financeiro.dto.ResumoCaixaResposta;
import com.procobajaerp.backend.financeiro.service.RelatorioFinanceiroService;
import com.procobajaerp.backend.seguranca.UsuarioAutenticado;

@RestController
@RequestMapping("/api/financeiro")
public class RelatorioFinanceiroController {

    private final RelatorioFinanceiroService relatorios;

    public RelatorioFinanceiroController(RelatorioFinanceiroService relatorios) {
        this.relatorios = relatorios;
    }

    @GetMapping("/resumo")
    public ResumoCaixaResposta resumo(@AuthenticationPrincipal UsuarioAutenticado eu) {
        return relatorios.resumoCaixa(eu.getId());
    }

    @GetMapping("/relatorios/gastos")
    public RelatorioGastosResposta gastos(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @RequestParam(required = false) Long subsistemaId,
            @RequestParam(required = false) Long eventoId) {
        return relatorios.relatorioGastos(eu.getId(), inicio, fim, subsistemaId, eventoId);
    }

    @GetMapping("/eventos/{eventoId}/registros")
    public RegistrosFinanceirosEventoResposta registrosPorEvento(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long eventoId,
            @RequestParam(defaultValue = "false") boolean incluirCancelados) {
        return relatorios.registrosPorEvento(eu.getId(), eventoId, incluirCancelados);
    }
}
