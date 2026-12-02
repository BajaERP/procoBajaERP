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

import com.procobajaerp.backend.pessoas.domain.SituacaoPresenca;
import com.procobajaerp.backend.pessoas.dto.ConfirmarVinculoPresencaRequisicao;
import com.procobajaerp.backend.pessoas.dto.CorrigirPresencaValidadaRequisicao;
import com.procobajaerp.backend.pessoas.dto.EditarPresencaRequisicao;
import com.procobajaerp.backend.pessoas.dto.IndicadoresPresencaResposta;
import com.procobajaerp.backend.pessoas.dto.ItemHistoricoPresencaResposta;
import com.procobajaerp.backend.pessoas.dto.OpcoesPessoasResposta;
import com.procobajaerp.backend.pessoas.dto.RegistrarChamadaLoteRequisicao;
import com.procobajaerp.backend.pessoas.dto.RegistroPresencaResposta;
import com.procobajaerp.backend.pessoas.dto.ValidarPresencasRequisicao;
import com.procobajaerp.backend.pessoas.service.PresencaService;
import com.procobajaerp.backend.seguranca.UsuarioAutenticado;

@RestController
@RequestMapping("/api/pessoas")
public class PresencaController {

    private final PresencaService presencas;

    public PresencaController(PresencaService presencas) {
        this.presencas = presencas;
    }

    @GetMapping("/opcoes")
    public OpcoesPessoasResposta opcoes(@AuthenticationPrincipal UsuarioAutenticado eu) {
        return presencas.opcoes(eu.getId());
    }

    @GetMapping("/presencas")
    public List<RegistroPresencaResposta> listar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @RequestParam(required = false) Long usuarioId,
            @RequestParam(required = false) Long subsistemaId,
            @RequestParam(required = false) SituacaoPresenca situacao,
            @RequestParam(required = false) Boolean validado,
            @RequestParam(required = false) Boolean vinculoEmRevisao,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim) {
        return presencas.listar(eu.getId(), usuarioId, subsistemaId, situacao, validado, vinculoEmRevisao, inicio, fim);
    }

    @GetMapping("/presencas/{id}")
    public RegistroPresencaResposta buscar(@AuthenticationPrincipal UsuarioAutenticado eu, @PathVariable Long id) {
        return presencas.buscar(eu.getId(), id);
    }

    @PostMapping("/presencas/lote")
    @ResponseStatus(HttpStatus.CREATED)
    public List<RegistroPresencaResposta> registrarChamadaLote(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @Valid @RequestBody RegistrarChamadaLoteRequisicao dados) {
        return presencas.registrarChamadaLote(eu.getId(), dados);
    }

    @PutMapping("/presencas/{id}")
    public RegistroPresencaResposta editarAntesDaValidacao(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id,
            @Valid @RequestBody EditarPresencaRequisicao dados) {
        return presencas.editarAntesDaValidacao(eu.getId(), id, dados);
    }

    @PostMapping("/presencas/{id}/confirmar-vinculo")
    public RegistroPresencaResposta confirmarVinculoHistorico(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id,
            @Valid @RequestBody ConfirmarVinculoPresencaRequisicao dados) {
        return presencas.confirmarVinculoHistorico(eu.getId(), id, dados);
    }

    @PostMapping("/presencas/validacao")
    public List<RegistroPresencaResposta> validarEmLote(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @Valid @RequestBody ValidarPresencasRequisicao dados) {
        return presencas.validarEmLote(eu.getId(), dados);
    }

    @PostMapping("/presencas/{id}/correcao")
    public RegistroPresencaResposta corrigirPosValidacao(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id,
            @Valid @RequestBody CorrigirPresencaValidadaRequisicao dados) {
        return presencas.corrigirPosValidacao(eu.getId(), id, dados);
    }

    @GetMapping("/presencas/{id}/historico")
    public List<ItemHistoricoPresencaResposta> historico(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id) {
        return presencas.listarHistorico(eu.getId(), id);
    }

    @GetMapping("/indicadores")
    public IndicadoresPresencaResposta indicadores(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @RequestParam(required = false) String mes,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @RequestParam(required = false) Long subsistemaId,
            @RequestParam(required = false) Long usuarioId) {
        return presencas.indicadores(eu.getId(), mes, inicio, fim, subsistemaId, usuarioId);
    }
}
