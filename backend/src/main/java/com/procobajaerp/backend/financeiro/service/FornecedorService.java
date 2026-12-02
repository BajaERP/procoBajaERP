package com.procobajaerp.backend.financeiro.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.procobajaerp.backend.equipe.domain.Usuario;
import com.procobajaerp.backend.equipe.service.CatalogoEquipeService;
import com.procobajaerp.backend.financeiro.domain.Fornecedor;
import com.procobajaerp.backend.financeiro.domain.PoliticaFinanceira;
import com.procobajaerp.backend.financeiro.dto.FornecedorDetalheResposta;
import com.procobajaerp.backend.financeiro.dto.SalvarFornecedorRequisicao;
import com.procobajaerp.backend.financeiro.repository.FornecedorRepository;
import com.procobajaerp.backend.shared.AcessoNegadoException;
import com.procobajaerp.backend.shared.NaoEncontradoException;

/** Cadastro e consulta de Fornecedores com proteção dos dados fiscais/contato conforme RF32. */
@Service
@Transactional
public class FornecedorService {

    private final FornecedorRepository fornecedores;
    private final CatalogoEquipeService equipe;

    public FornecedorService(FornecedorRepository fornecedores, CatalogoEquipeService equipe) {
        this.fornecedores = fornecedores;
        this.equipe = equipe;
    }

    @Transactional(readOnly = true)
    public List<FornecedorDetalheResposta> listar(Long atorId, Boolean apenasAtivos) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        if (!PoliticaFinanceira.podeVerFornecedores(ator)) {
            throw new AcessoNegadoException("Seu Perfil não permite consultar Fornecedores.");
        }
        boolean autorizadoDadosRestritos = PoliticaFinanceira.isFinanceiro(ator);
        List<Fornecedor> lista = Boolean.TRUE.equals(apenasAtivos)
                ? fornecedores.findByAtivoTrueOrderByNomeAscIdAsc()
                : fornecedores.findAllByOrderByNomeAscIdAsc();
        return lista.stream()
                .map(f -> FornecedorDetalheResposta.de(f, autorizadoDadosRestritos))
                .toList();
    }

    public FornecedorDetalheResposta criar(Long atorId, SalvarFornecedorRequisicao dados) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        if (!PoliticaFinanceira.podeVerFornecedores(ator)) {
            throw new AcessoNegadoException("Seu Perfil não permite cadastrar Fornecedores.");
        }
        boolean financeiro = PoliticaFinanceira.isFinanceiro(ator);
        Fornecedor novo = fornecedores.save(new Fornecedor(
                dados.nome().strip(),
                financeiro ? normalizar(dados.documentoFiscal()) : null,
                financeiro ? normalizar(dados.contato()) : null,
                normalizar(dados.siteUrl()),
                financeiro ? normalizar(dados.observacoes()) : null));
        return FornecedorDetalheResposta.de(novo, financeiro);
    }

    public FornecedorDetalheResposta editar(Long atorId, Long id, SalvarFornecedorRequisicao dados) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        if (!PoliticaFinanceira.podeGerenciarFornecedores(ator)) {
            throw new AcessoNegadoException("Apenas Capitão ou Gestor Financeiro pode editar Fornecedores.");
        }
        Fornecedor fornecedor = fornecedores.findById(id)
                .orElseThrow(() -> new NaoEncontradoException("Fornecedor não encontrado."));
        boolean ativo = dados.ativo() == null ? fornecedor.isAtivo() : dados.ativo();
        fornecedor.atualizar(
                dados.nome().strip(),
                normalizar(dados.documentoFiscal()),
                normalizar(dados.contato()),
                normalizar(dados.siteUrl()),
                normalizar(dados.observacoes()),
                ativo);
        return FornecedorDetalheResposta.de(fornecedor, true);
    }

    private static String normalizar(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }
}
