package com.procobajaerp.backend.pessoas.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.procobajaerp.backend.pessoas.dto.AtualizarPrevistasRequisicao;
import com.procobajaerp.backend.pessoas.dto.CorrigirParticipacaoValidadaRequisicao;
import com.procobajaerp.backend.pessoas.dto.ItemHistoricoParticipacaoResposta;
import com.procobajaerp.backend.pessoas.dto.ParticipacaoEventoResposta;
import com.procobajaerp.backend.pessoas.dto.ParticipacoesEventoResposta;
import com.procobajaerp.backend.pessoas.dto.RegistrarChamadaEventoRequisicao;
import com.procobajaerp.backend.pessoas.dto.ValidarPresencasRequisicao;
import com.procobajaerp.backend.pessoas.service.ParticipacaoEventoService;
import com.procobajaerp.backend.seguranca.UsuarioAutenticado;

@RestController
@RequestMapping("/api/pessoas/eventos/{eventoId}/participacoes")
public class ParticipacaoEventoController {

    private final ParticipacaoEventoService participacoes;

    public ParticipacaoEventoController(ParticipacaoEventoService participacoes) {
        this.participacoes = participacoes;
    }

    @GetMapping
    public ParticipacoesEventoResposta listar(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long eventoId) {
        return participacoes.listar(sessao.getId(), eventoId);
    }

    @GetMapping("/{id}/historico")
    public List<ItemHistoricoParticipacaoResposta> listarHistorico(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long eventoId,
            @PathVariable Long id) {
        return participacoes.listarHistorico(sessao.getId(), eventoId, id);
    }

    @PutMapping("/previstas")
    public List<ParticipacaoEventoResposta> atualizarPrevistas(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long eventoId,
            @Valid @RequestBody(required = false) AtualizarPrevistasRequisicao requisicao) {
        return participacoes.atualizarPrevistas(sessao.getId(), eventoId, requisicao);
    }

    @PostMapping("/chamada")
    public List<ParticipacaoEventoResposta> registrarChamada(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long eventoId,
            @Valid @RequestBody RegistrarChamadaEventoRequisicao requisicao) {
        return participacoes.registrarChamada(sessao.getId(), eventoId, requisicao);
    }

    @PostMapping("/validacao")
    public List<ParticipacaoEventoResposta> validarEmLote(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long eventoId,
            @Valid @RequestBody ValidarPresencasRequisicao requisicao) {
        return participacoes.validarEmLote(sessao.getId(), eventoId, requisicao);
    }

    @PostMapping("/{id}/correcao")
    public ParticipacaoEventoResposta corrigirPosValidacao(
            @AuthenticationPrincipal UsuarioAutenticado sessao,
            @PathVariable Long eventoId,
            @PathVariable Long id,
            @Valid @RequestBody CorrigirParticipacaoValidadaRequisicao requisicao) {
        return participacoes.corrigirPosValidacao(sessao.getId(), eventoId, id, requisicao);
    }
}
