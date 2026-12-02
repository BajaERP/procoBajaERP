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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.procobajaerp.backend.financeiro.domain.StatusCompra;
import com.procobajaerp.backend.financeiro.dto.CancelarRegistroFinanceiroRequisicao;
import com.procobajaerp.backend.financeiro.dto.CompraDetalheResposta;
import com.procobajaerp.backend.financeiro.dto.CompraResumoResposta;
import com.procobajaerp.backend.financeiro.dto.DefinirPrevisaoPagamentoRequisicao;
import com.procobajaerp.backend.financeiro.dto.RegistrarPagamentoCompraRequisicao;
import com.procobajaerp.backend.financeiro.dto.RegistrarReembolsoRequisicao;
import com.procobajaerp.backend.financeiro.service.CompraService;
import com.procobajaerp.backend.seguranca.UsuarioAutenticado;

@RestController
@RequestMapping("/api/financeiro/compras")
public class CompraController {

    private final CompraService compras;

    public CompraController(CompraService compras) {
        this.compras = compras;
    }

    @GetMapping
    public List<CompraResumoResposta> listar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @RequestParam(required = false) StatusCompra status,
            @RequestParam(required = false) Long subsistemaId,
            @RequestParam(required = false) Long eventoId,
            @RequestParam(required = false) Boolean somenteSemPagamento,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim) {
        return compras.listar(eu.getId(), status, subsistemaId, eventoId, somenteSemPagamento, inicio, fim);
    }

    @GetMapping("/{id}")
    public CompraDetalheResposta buscar(@AuthenticationPrincipal UsuarioAutenticado eu, @PathVariable Long id) {
        return compras.buscar(eu.getId(), id);
    }

    @PutMapping("/{id}/previsao-pagamento")
    public CompraDetalheResposta definirPrevisao(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id,
            @Valid @RequestBody DefinirPrevisaoPagamentoRequisicao dados) {
        return compras.definirPrevisaoPagamento(eu.getId(), id, dados);
    }

    @PostMapping("/{id}/cancelamento")
    public CompraDetalheResposta cancelar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id,
            @Valid @RequestBody CancelarRegistroFinanceiroRequisicao dados) {
        return compras.cancelarCompra(eu.getId(), id, dados);
    }

    @PostMapping("/{id}/pagamento")
    public CompraDetalheResposta registrarPagamento(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id,
            @Valid @RequestBody RegistrarPagamentoCompraRequisicao dados) {
        return compras.registrarPagamento(eu.getId(), id, dados);
    }

    @PostMapping("/{id}/pagamento/cancelamento")
    public CompraDetalheResposta cancelarPagamento(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id,
            @Valid @RequestBody CancelarRegistroFinanceiroRequisicao dados) {
        return compras.cancelarPagamento(eu.getId(), id, dados);
    }

    @PostMapping("/{id}/reembolsos")
    @ResponseStatus(HttpStatus.CREATED)
    public CompraDetalheResposta registrarReembolso(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id,
            @Valid @RequestBody RegistrarReembolsoRequisicao dados) {
        return compras.registrarReembolso(eu.getId(), id, dados);
    }
}
