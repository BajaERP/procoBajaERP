package com.procobajaerp.backend.financeiro.service;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.procobajaerp.backend.equipe.domain.Usuario;
import com.procobajaerp.backend.equipe.service.CatalogoEquipeService;
import com.procobajaerp.backend.financeiro.domain.CategoriaFinanceira;
import com.procobajaerp.backend.financeiro.domain.EventoFinanceiroRef;
import com.procobajaerp.backend.financeiro.domain.MovimentacaoFinanceira;
import com.procobajaerp.backend.financeiro.domain.OrigemMovimentacao;
import com.procobajaerp.backend.financeiro.domain.PoliticaFinanceira;
import com.procobajaerp.backend.financeiro.domain.PrevisaoFinanceira;
import com.procobajaerp.backend.financeiro.domain.SituacaoMovimentacao;
import com.procobajaerp.backend.financeiro.domain.SituacaoPrevisaoFinanceira;
import com.procobajaerp.backend.financeiro.domain.TipoMovimentacao;
import com.procobajaerp.backend.financeiro.domain.ValoresBrl;
import com.procobajaerp.backend.financeiro.dto.CancelarRegistroFinanceiroRequisicao;
import com.procobajaerp.backend.financeiro.dto.CriarMovimentacaoRequisicao;
import com.procobajaerp.backend.financeiro.dto.CriarPrevisaoRequisicao;
import com.procobajaerp.backend.financeiro.dto.MovimentacaoResposta;
import com.procobajaerp.backend.financeiro.dto.PrevisaoResposta;
import com.procobajaerp.backend.financeiro.dto.RealizarPrevisaoRequisicao;
import com.procobajaerp.backend.financeiro.repository.CategoriaFinanceiraRepository;
import com.procobajaerp.backend.financeiro.repository.EventoFinanceiroRepository;
import com.procobajaerp.backend.financeiro.repository.MovimentacaoFinanceiraRepository;
import com.procobajaerp.backend.financeiro.repository.PrevisaoFinanceiraRepository;
import com.procobajaerp.backend.financeiro.repository.SolicitacaoCompraRepository;
import com.procobajaerp.backend.shared.AcessoNegadoException;
import com.procobajaerp.backend.shared.ConflitoException;
import com.procobajaerp.backend.shared.NaoEncontradoException;
import com.procobajaerp.backend.shared.RegraDeNegocioException;

/** Operação de Movimentações de caixa e Previsões financeiras avulsas (#72). */
@Service
@Transactional
public class CaixaFinanceiroService {

    private final MovimentacaoFinanceiraRepository movimentacoes;
    private final PrevisaoFinanceiraRepository previsoes;
    private final CategoriaFinanceiraRepository categorias;
    private final EventoFinanceiroRepository eventos;
    private final SolicitacaoCompraRepository solicitacoes;
    private final CatalogoEquipeService equipe;

    public CaixaFinanceiroService(MovimentacaoFinanceiraRepository movimentacoes,
            PrevisaoFinanceiraRepository previsoes,
            CategoriaFinanceiraRepository categorias,
            EventoFinanceiroRepository eventos,
            SolicitacaoCompraRepository solicitacoes,
            CatalogoEquipeService equipe) {
        this.movimentacoes = movimentacoes;
        this.previsoes = previsoes;
        this.categorias = categorias;
        this.eventos = eventos;
        this.solicitacoes = solicitacoes;
        this.equipe = equipe;
    }

    @Transactional(readOnly = true)
    public List<MovimentacaoResposta> listarMovimentacoes(Long atorId, TipoMovimentacao tipo,
            SituacaoMovimentacao situacao, OrigemMovimentacao origem, Long categoriaId, Long eventoId,
            LocalDate inicio, LocalDate fim) {
        exigirFinanceiro(atorId);
        validarPeriodo(inicio, fim);

        return movimentacoes.listarCompletas().stream()
                .filter(m -> tipo == null || m.getTipo() == tipo)
                .filter(m -> situacao == null || m.getSituacao() == situacao)
                .filter(m -> origem == null || m.getOrigem() == origem)
                .filter(m -> categoriaId == null || m.getCategoria().getId().equals(categoriaId))
                .filter(m -> eventoId == null || (m.getEvento() != null && m.getEvento().getId().equals(eventoId)))
                .filter(m -> inicio == null || !m.getDataMovimentacao().isBefore(inicio))
                .filter(m -> fim == null || !m.getDataMovimentacao().isAfter(fim))
                .map(MovimentacaoResposta::de)
                .toList();
    }

    @Transactional(readOnly = true)
    public MovimentacaoResposta buscarMovimentacao(Long atorId, Long id) {
        exigirFinanceiro(atorId);
        MovimentacaoFinanceira mov = movimentacoes.buscarCompleta(id)
                .orElseThrow(() -> new NaoEncontradoException("Movimentação financeira não encontrada."));
        return MovimentacaoResposta.de(mov);
    }

    public MovimentacaoResposta registrarMovimentacaoAvulsa(Long atorId, CriarMovimentacaoRequisicao dados) {
        Usuario ator = exigirFinanceiro(atorId);
        CategoriaFinanceira categoria = exigirCategoriaAtivaCompativel(dados.categoriaId(), dados.tipo());
        EventoFinanceiroRef evento = resolverEvento(dados.eventoId());

        MovimentacaoFinanceira salva = movimentacoes.saveAndFlush(new MovimentacaoFinanceira(
                dados.tipo(),
                categoria,
                ValoresBrl.deCentavos(dados.valorCentavos()),
                dados.descricao().strip(),
                dados.dataMovimentacao(),
                null,
                null,
                evento,
                ator,
                OffsetDateTime.now()));
        return MovimentacaoResposta.de(salva);
    }

    public MovimentacaoResposta cancelarMovimentacao(Long atorId, Long id, CancelarRegistroFinanceiroRequisicao dados) {
        Usuario ator = exigirFinanceiro(atorId);
        movimentacoes.travar(id)
                .orElseThrow(() -> new NaoEncontradoException("Movimentação financeira não encontrada."));
        MovimentacaoFinanceira mov = movimentacoes.buscarCompleta(id)
                .orElseThrow(() -> new NaoEncontradoException("Movimentação financeira não encontrada."));

        if (mov.getSituacao() == SituacaoMovimentacao.CANCELADA) {
            throw new ConflitoException("Esta Movimentação financeira já foi cancelada.");
        }
        if (mov.getCompraId() != null) {
            throw new ConflitoException(
                    "Saída vinculada ao Pagamento de Compra deve ser corrigida pela rota /api/financeiro/compras/"
                            + mov.getCompraId() + "/pagamento/cancelamento.",
                    Map.of("codigo", "USE_CANCELAMENTO_PAGAMENTO_COMPRA"));
        }

        OffsetDateTime agora = OffsetDateTime.now();
        previsoes.findByMovimentacaoEfetivaId(mov.getId()).ifPresent(prev -> {
            prev.reabrirPendente(agora);
            previsoes.flush();
        });

        mov.cancelar(ator, agora, dados.motivo().strip());
        movimentacoes.flush();
        return MovimentacaoResposta.de(mov);
    }

    @Transactional(readOnly = true)
    public List<PrevisaoResposta> listarPrevisoes(Long atorId, TipoMovimentacao tipo,
            SituacaoPrevisaoFinanceira situacao, Long categoriaId, Long eventoId, Boolean somenteVinculadasACompra,
            LocalDate inicio, LocalDate fim) {
        exigirFinanceiro(atorId);
        validarPeriodo(inicio, fim);

        List<PrevisaoFinanceira> filtradas = previsoes.listarCompletas().stream()
                .filter(p -> tipo == null || p.getTipo() == tipo)
                .filter(p -> situacao == null || p.getSituacao() == situacao)
                .filter(p -> categoriaId == null || p.getCategoria().getId().equals(categoriaId))
                .filter(p -> eventoId == null || (p.getEvento() != null && p.getEvento().getId().equals(eventoId)))
                .filter(p -> !Boolean.TRUE.equals(somenteVinculadasACompra) || p.getCompraId() != null)
                .filter(p -> inicio == null || !p.getDataPrevista().isBefore(inicio))
                .filter(p -> fim == null || !p.getDataPrevista().isAfter(fim))
                .toList();

        List<Long> movIds = filtradas.stream()
                .map(PrevisaoFinanceira::getMovimentacaoEfetivaId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, MovimentacaoResposta> efetivasPorId = movIds.isEmpty() ? Map.of()
                : movimentacoes.findAllById(movIds).stream()
                        .map(m -> movimentacoes.buscarCompleta(m.getId()).orElse(m))
                        .collect(Collectors.toMap(MovimentacaoFinanceira::getId, MovimentacaoResposta::de,
                                (a, b) -> a));

        return filtradas.stream()
                .map(p -> PrevisaoResposta.de(p,
                        p.getMovimentacaoEfetivaId() == null ? null : efetivasPorId.get(p.getMovimentacaoEfetivaId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public PrevisaoResposta buscarPrevisao(Long atorId, Long id) {
        exigirFinanceiro(atorId);
        PrevisaoFinanceira prev = previsoes.buscarCompleta(id)
                .orElseThrow(() -> new NaoEncontradoException("Previsão financeira não encontrada."));
        MovimentacaoResposta efetiva = prev.getMovimentacaoEfetivaId() == null ? null
                : movimentacoes.buscarCompleta(prev.getMovimentacaoEfetivaId()).map(MovimentacaoResposta::de).orElse(null);
        return PrevisaoResposta.de(prev, efetiva);
    }

    public PrevisaoResposta criarPrevisaoAvulsa(Long atorId, CriarPrevisaoRequisicao dados) {
        Usuario ator = exigirFinanceiro(atorId);
        CategoriaFinanceira categoria = exigirCategoriaAtivaCompativel(dados.categoriaId(), dados.tipo());
        if (dados.solicitacaoId() != null && !solicitacoes.existsById(dados.solicitacaoId())) {
            throw new NaoEncontradoException("Solicitação informada não encontrada.");
        }
        EventoFinanceiroRef evento = resolverEvento(dados.eventoId());

        PrevisaoFinanceira salva = previsoes.saveAndFlush(new PrevisaoFinanceira(
                dados.descricao().strip(),
                dados.tipo(),
                categoria,
                ValoresBrl.deCentavos(dados.valorEstimadoCentavos()),
                dados.dataPrevista(),
                dados.solicitacaoId(),
                null,
                evento,
                ator,
                OffsetDateTime.now()));
        return PrevisaoResposta.de(salva, null);
    }

    public PrevisaoResposta realizarPrevisaoAvulsa(Long atorId, Long id, RealizarPrevisaoRequisicao dados) {
        Usuario ator = exigirFinanceiro(atorId);
        previsoes.travar(id)
                .orElseThrow(() -> new NaoEncontradoException("Previsão financeira não encontrada."));
        PrevisaoFinanceira prev = previsoes.buscarCompleta(id)
                .orElseThrow(() -> new NaoEncontradoException("Previsão financeira não encontrada."));

        if (prev.getCompraId() != null) {
            throw new ConflitoException(
                    "Previsão vinculada a Compra é realizada automaticamente ao registrar o Pagamento da Compra.",
                    Map.of("codigo", "PREVISAO_VINCULADA_A_COMPRA"));
        }
        if (prev.getSituacao() != SituacaoPrevisaoFinanceira.PENDENTE) {
            throw new ConflitoException("Apenas Previsões pendentes podem ser realizadas.");
        }

        OffsetDateTime agora = OffsetDateTime.now();
        String descricao = normalizar(dados.descricao()) != null ? normalizar(dados.descricao()) : prev.getDescricao();
        MovimentacaoFinanceira mov = movimentacoes.saveAndFlush(new MovimentacaoFinanceira(
                prev.getTipo(),
                prev.getCategoria(),
                ValoresBrl.deCentavos(dados.valorEfetivoCentavos()),
                descricao,
                dados.dataMovimentacao(),
                null,
                null,
                prev.getEvento(),
                ator,
                agora));

        prev.realizar(mov.getId(), agora);
        previsoes.flush();
        return PrevisaoResposta.de(prev, MovimentacaoResposta.de(mov));
    }

    public PrevisaoResposta cancelarPrevisaoAvulsa(Long atorId, Long id, CancelarRegistroFinanceiroRequisicao dados) {
        Usuario ator = exigirFinanceiro(atorId);
        previsoes.travar(id)
                .orElseThrow(() -> new NaoEncontradoException("Previsão financeira não encontrada."));
        PrevisaoFinanceira prev = previsoes.buscarCompleta(id)
                .orElseThrow(() -> new NaoEncontradoException("Previsão financeira não encontrada."));

        if (prev.getCompraId() != null) {
            throw new ConflitoException(
                    "Previsão vinculada a Compra é gerenciada pelo cancelamento ou reabertura da Compra.",
                    Map.of("codigo", "PREVISAO_VINCULADA_A_COMPRA"));
        }
        if (prev.getSituacao() != SituacaoPrevisaoFinanceira.PENDENTE) {
            throw new ConflitoException("Apenas Previsões pendentes podem ser canceladas.");
        }

        prev.cancelar(ator, OffsetDateTime.now(), dados.motivo().strip());
        previsoes.flush();
        return PrevisaoResposta.de(prev, null);
    }

    public CategoriaFinanceira exigirCategoriaAtivaCompativel(Long categoriaId, TipoMovimentacao tipoEsperado) {
        CategoriaFinanceira categoria = categorias.findById(categoriaId)
                .orElseThrow(() -> new NaoEncontradoException("Categoria financeira não encontrada."));
        if (!categoria.isAtivo()) {
            throw new RegraDeNegocioException(
                    "A Categoria financeira selecionada está desativada.",
                    Map.of("codigo", "CATEGORIA_INATIVA", "erros", Map.of("categoriaId", "Escolha uma Categoria ativa.")));
        }
        if (categoria.getTipo() != tipoEsperado) {
            throw new RegraDeNegocioException(
                    "A Categoria \"" + categoria.getNome() + "\" é do tipo " + categoria.getTipo()
                            + " e não pode ser usada em lançamentos de " + tipoEsperado + ".",
                    Map.of("codigo", "CATEGORIA_INCOMPATIVEL", "erros",
                            Map.of("categoriaId", "Selecione uma Categoria do tipo " + tipoEsperado + ".")));
        }
        return categoria;
    }

    private Usuario exigirFinanceiro(Long atorId) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        if (!PoliticaFinanceira.isFinanceiro(ator)) {
            throw new AcessoNegadoException(
                    "Apenas Capitão ou Gestor Financeiro pode operar ou consultar caixa e Previsões.");
        }
        return ator;
    }

    private EventoFinanceiroRef resolverEvento(Long eventoId) {
        if (eventoId == null) {
            return null;
        }
        return eventos.findById(eventoId)
                .orElseThrow(() -> new NaoEncontradoException("Evento não encontrado."));
    }

    private static void validarPeriodo(LocalDate inicio, LocalDate fim) {
        if (inicio != null && fim != null && inicio.isAfter(fim)) {
            throw new RegraDeNegocioException(
                    "A data inicial não pode ser posterior à data final.",
                    Map.of("codigo", "PERIODO_INVALIDO", "erros", Map.of("inicio", "Início maior que fim.")));
        }
    }

    private static String normalizar(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }
}
