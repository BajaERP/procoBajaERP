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

import com.procobajaerp.backend.financeiro.dto.FornecedorDetalheResposta;
import com.procobajaerp.backend.financeiro.dto.SalvarFornecedorRequisicao;
import com.procobajaerp.backend.financeiro.service.FornecedorService;
import com.procobajaerp.backend.seguranca.UsuarioAutenticado;

@RestController
@RequestMapping("/api/financeiro/fornecedores")
public class FornecedorController {

    private final FornecedorService fornecedores;

    public FornecedorController(FornecedorService fornecedores) {
        this.fornecedores = fornecedores;
    }

    @GetMapping
    public List<FornecedorDetalheResposta> listar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @RequestParam(required = false) Boolean apenasAtivos) {
        return fornecedores.listar(eu.getId(), apenasAtivos);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FornecedorDetalheResposta criar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @Valid @RequestBody SalvarFornecedorRequisicao dados) {
        return fornecedores.criar(eu.getId(), dados);
    }

    @PutMapping("/{id}")
    public FornecedorDetalheResposta editar(
            @AuthenticationPrincipal UsuarioAutenticado eu,
            @PathVariable Long id,
            @Valid @RequestBody SalvarFornecedorRequisicao dados) {
        return fornecedores.editar(eu.getId(), id, dados);
    }
}
