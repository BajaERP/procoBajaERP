package com.procobajaerp.backend.financeiro.service;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.procobajaerp.backend.equipe.domain.Usuario;
import com.procobajaerp.backend.equipe.service.CatalogoEquipeService;
import com.procobajaerp.backend.financeiro.domain.CategoriaFinanceira;
import com.procobajaerp.backend.financeiro.domain.PoliticaFinanceira;
import com.procobajaerp.backend.financeiro.domain.TipoMovimentacao;
import com.procobajaerp.backend.financeiro.dto.CategoriaFinanceiraDetalheResposta;
import com.procobajaerp.backend.financeiro.dto.SalvarCategoriaRequisicao;
import com.procobajaerp.backend.financeiro.repository.CategoriaFinanceiraRepository;
import com.procobajaerp.backend.financeiro.repository.MovimentacaoFinanceiraRepository;
import com.procobajaerp.backend.financeiro.repository.PrevisaoFinanceiraRepository;
import com.procobajaerp.backend.shared.AcessoNegadoException;
import com.procobajaerp.backend.shared.ConflitoException;
import com.procobajaerp.backend.shared.NaoEncontradoException;

/** Cadastro e manutenção de Categorias financeiras, restrito a Capitão e Gestor Financeiro (#72). */
@Service
@Transactional
public class CategoriaFinanceiraService {

    private final CategoriaFinanceiraRepository categorias;
    private final MovimentacaoFinanceiraRepository movimentacoes;
    private final PrevisaoFinanceiraRepository previsoes;
    private final CatalogoEquipeService equipe;

    public CategoriaFinanceiraService(CategoriaFinanceiraRepository categorias,
            MovimentacaoFinanceiraRepository movimentacoes,
            PrevisaoFinanceiraRepository previsoes,
            CatalogoEquipeService equipe) {
        this.categorias = categorias;
        this.movimentacoes = movimentacoes;
        this.previsoes = previsoes;
        this.equipe = equipe;
    }

    @Transactional(readOnly = true)
    public List<CategoriaFinanceiraDetalheResposta> listar(Long atorId, TipoMovimentacao tipo, Boolean apenasAtivas) {
        exigirFinanceiro(atorId);
        return categorias.findAllByOrderByTipoAscNomeAscIdAsc().stream()
                .filter(c -> tipo == null || c.getTipo() == tipo)
                .filter(c -> !Boolean.TRUE.equals(apenasAtivas) || c.isAtivo())
                .map(CategoriaFinanceiraDetalheResposta::de)
                .toList();
    }

    public CategoriaFinanceiraDetalheResposta criar(Long atorId, SalvarCategoriaRequisicao dados) {
        exigirFinanceiro(atorId);
        String nome = dados.nome().strip();
        if (categorias.findByTipoAndNomeIgnoreCase(dados.tipo(), nome).isPresent()) {
            throw new ConflitoException("Já existe uma Categoria cadastrada com este nome para o mesmo tipo.");
        }
        CategoriaFinanceira criada = categorias.saveAndFlush(new CategoriaFinanceira(
                nome, dados.tipo(), normalizar(dados.descricao())));
        return CategoriaFinanceiraDetalheResposta.de(criada);
    }

    public CategoriaFinanceiraDetalheResposta editar(Long atorId, Long id, SalvarCategoriaRequisicao dados) {
        exigirFinanceiro(atorId);
        CategoriaFinanceira categoria = categorias.findById(id)
                .orElseThrow(() -> new NaoEncontradoException("Categoria financeira não encontrada."));

        if (dados.tipo() != categoria.getTipo()
                && (movimentacoes.existsByCategoriaId(id) || previsoes.existsByCategoriaId(id))) {
            throw new ConflitoException(
                    "Não é possível alterar o tipo de uma Categoria que já possui Movimentações ou Previsões vinculadas.");
        }

        String nome = dados.nome().strip();
        Optional<CategoriaFinanceira> existente = categorias.findByTipoAndNomeIgnoreCase(dados.tipo(), nome);
        if (existente.isPresent() && !existente.get().getId().equals(id)) {
            throw new ConflitoException("Já existe outra Categoria com este nome para o mesmo tipo.");
        }

        boolean ativo = dados.ativo() == null ? categoria.isAtivo() : dados.ativo();
        categoria.atualizar(nome, dados.tipo(), normalizar(dados.descricao()), ativo);
        categorias.flush();
        return CategoriaFinanceiraDetalheResposta.de(categoria);
    }

    private void exigirFinanceiro(Long atorId) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        if (!PoliticaFinanceira.isFinanceiro(ator)) {
            throw new AcessoNegadoException(
                    "Apenas Capitão ou Gestor Financeiro pode gerenciar Categorias financeiras.");
        }
    }

    private static String normalizar(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }
}
