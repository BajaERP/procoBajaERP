package com.procobajaerp.backend.financeiro.controller;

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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.procobajaerp.backend.financeiro.domain.TipoMovimentacao;
import com.procobajaerp.backend.financeiro.dto.CategoriaFinanceiraDetalheResposta;
import com.procobajaerp.backend.financeiro.dto.SalvarCategoriaRequisicao;
import com.procobajaerp.backend.financeiro.service.CategoriaFinanceiraService;
import com.procobajaerp.backend.seguranca.UsuarioAutenticado;

@RestController
@RequestMapping("/api/financeiro/categorias")
public class CategoriaFinanceiraController {

    private final CategoriaFinanceiraService categorias;

    public CategoriaFinanceiraController(CategoriaFinanceiraService categorias) {
        this.categorias = categorias;
    }

    @GetMapping
    public List<CategoriaFinanceiraDetalheResposta> listar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @RequestParam(required = false) TipoMovimentacao tipo,
            @RequestParam(required = false) Boolean apenasAtivas) {
        return categorias.listar(eu.getId(), tipo, apenasAtivas);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CategoriaFinanceiraDetalheResposta criar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @Valid @RequestBody SalvarCategoriaRequisicao dados) {
        return categorias.criar(eu.getId(), dados);
    }

    @PutMapping("/{id}")
    public CategoriaFinanceiraDetalheResposta editar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id,
            @Valid @RequestBody SalvarCategoriaRequisicao dados) {
        return categorias.editar(eu.getId(), id, dados);
    }
}
