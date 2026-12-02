package com.procobajaerp.backend.financeiro.controller;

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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.procobajaerp.backend.financeiro.domain.EscopoCompra;
import com.procobajaerp.backend.financeiro.domain.StatusCompra;
import com.procobajaerp.backend.financeiro.dto.CancelarSolicitacaoRequisicao;
import com.procobajaerp.backend.financeiro.dto.CriarSolicitacaoRequisicao;
import com.procobajaerp.backend.financeiro.dto.EditarSolicitacaoRequisicao;
import com.procobajaerp.backend.financeiro.dto.HistoricoSolicitacaoResposta;
import com.procobajaerp.backend.financeiro.dto.MotivoOpcionalRequisicao;
import com.procobajaerp.backend.financeiro.dto.OpcoesFinanceiroResposta;
import com.procobajaerp.backend.financeiro.dto.RegistrarDecisaoRequisicao;
import com.procobajaerp.backend.financeiro.dto.SalvarOrcamentoRequisicao;
import com.procobajaerp.backend.financeiro.dto.SolicitacaoDetalheResposta;
import com.procobajaerp.backend.financeiro.dto.SolicitacaoResumoResposta;
import com.procobajaerp.backend.financeiro.service.SolicitacaoCompraService;
import com.procobajaerp.backend.seguranca.UsuarioAutenticado;

@RestController
@RequestMapping("/api/financeiro")
public class SolicitacaoCompraController {

    private final SolicitacaoCompraService solicitacoes;

    public SolicitacaoCompraController(SolicitacaoCompraService solicitacoes) {
        this.solicitacoes = solicitacoes;
    }

    @GetMapping("/opcoes")
    public OpcoesFinanceiroResposta opcoes(@AuthenticationPrincipal UsuarioAutenticado eu) {
        return solicitacoes.opcoes(eu.getId());
    }

    @GetMapping("/solicitacoes")
    public List<SolicitacaoResumoResposta> listar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @RequestParam(required = false) StatusCompra status,
            @RequestParam(required = false) EscopoCompra escopo,
            @RequestParam(required = false) Long subsistemaId,
            @RequestParam(required = false) Long solicitanteId,
            @RequestParam(required = false) Boolean apenasMinhas,
            @RequestParam(required = false) Long eventoId,
            @RequestParam(required = false) String busca) {
        return solicitacoes.listar(eu.getId(), status, escopo, subsistemaId, solicitanteId, apenasMinhas, eventoId,
                busca);
    }

    @GetMapping("/solicitacoes/{id}")
    public SolicitacaoDetalheResposta buscar(@AuthenticationPrincipal UsuarioAutenticado eu, @PathVariable Long id) {
        return solicitacoes.buscar(eu.getId(), id);
    }

    @GetMapping("/solicitacoes/{id}/historico")
    public HistoricoSolicitacaoResposta historico(@AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id) {
        return solicitacoes.historico(eu.getId(), id);
    }

    @PostMapping("/solicitacoes")
    @ResponseStatus(HttpStatus.CREATED)
    public SolicitacaoDetalheResposta criar(@AuthenticationPrincipal UsuarioAutenticado eu,
            @Valid @RequestBody CriarSolicitacaoRequisicao dados) {
        return solicitacoes.criar(eu.getId(), dados);
    }

    @PutMapping("/solicitacoes/{id}")
    public SolicitacaoDetalheResposta editar(@AuthenticationPrincipal UsuarioAutenticado eu, @PathVariable Long id,
            @Valid @RequestBody EditarSolicitacaoRequisicao dados) {
        return solicitacoes.editar(eu.getId(), id, dados);
    }

    @PostMapping("/solicitacoes/{id}/orcamentos")
    @ResponseStatus(HttpStatus.CREATED)
    public SolicitacaoDetalheResposta adicionarOrcamento(@AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id, @Valid @RequestBody SalvarOrcamentoRequisicao dados) {
        return solicitacoes.adicionarOrcamento(eu.getId(), id, dados);
    }

    @PutMapping("/solicitacoes/{id}/orcamentos/{orcamentoId}")
    public SolicitacaoDetalheResposta editarOrcamento(@AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id, @PathVariable Long orcamentoId,
            @Valid @RequestBody SalvarOrcamentoRequisicao dados) {
        return solicitacoes.editarOrcamento(eu.getId(), id, orcamentoId, dados);
    }

    @DeleteMapping("/solicitacoes/{id}/orcamentos/{orcamentoId}")
    public SolicitacaoDetalheResposta removerOrcamento(@AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id, @PathVariable Long orcamentoId) {
        return solicitacoes.removerOrcamento(eu.getId(), id, orcamentoId);
    }

    @PostMapping("/solicitacoes/{id}/envio")
    public SolicitacaoDetalheResposta enviar(@AuthenticationPrincipal UsuarioAutenticado eu, @PathVariable Long id,
            @RequestBody(required = false) MotivoOpcionalRequisicao dados) {
        return solicitacoes.enviar(eu.getId(), id, dados);
    }

    @PostMapping("/solicitacoes/{id}/retirada")
    public SolicitacaoDetalheResposta retirar(@AuthenticationPrincipal UsuarioAutenticado eu, @PathVariable Long id,
            @RequestBody(required = false) MotivoOpcionalRequisicao dados) {
        return solicitacoes.retirar(eu.getId(), id, dados);
    }

    @PostMapping("/solicitacoes/{id}/nova-revisao")
    public SolicitacaoDetalheResposta novaRevisao(@AuthenticationPrincipal UsuarioAutenticado eu, @PathVariable Long id,
            @RequestBody(required = false) MotivoOpcionalRequisicao dados) {
        return solicitacoes.novaRevisao(eu.getId(), id, dados);
    }

    @PostMapping("/solicitacoes/{id}/cancelamento")
    public SolicitacaoDetalheResposta cancelar(@AuthenticationPrincipal UsuarioAutenticado eu, @PathVariable Long id,
            @Valid @RequestBody CancelarSolicitacaoRequisicao dados) {
        return solicitacoes.cancelar(eu.getId(), id, dados);
    }

    @PostMapping("/solicitacoes/{id}/decisoes")
    public SolicitacaoDetalheResposta decidir(@AuthenticationPrincipal UsuarioAutenticado eu, @PathVariable Long id,
            @Valid @RequestBody RegistrarDecisaoRequisicao dados) {
        return solicitacoes.decidir(eu.getId(), id, dados);
    }
}
