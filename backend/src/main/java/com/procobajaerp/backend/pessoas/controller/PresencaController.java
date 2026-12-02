package com.procobajaerp.backend.pessoas.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.procobajaerp.backend.pessoas.dto.ConfirmarVinculoPresencaRequisicao;
import com.procobajaerp.backend.pessoas.dto.EditarPresencaRequisicao;
import com.procobajaerp.backend.pessoas.dto.ItemHistoricoPresencaResposta;
import com.procobajaerp.backend.pessoas.dto.OpcoesPessoasResposta;
import com.procobajaerp.backend.pessoas.dto.RegistrarChamadaLoteRequisicao;
import com.procobajaerp.backend.pessoas.dto.RegistroPresencaResposta;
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

    @GetMapping("/presencas/{id}/historico")
    public List<ItemHistoricoPresencaResposta> historico(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id) {
        return presencas.listarHistorico(eu.getId(), id);
    }
}
