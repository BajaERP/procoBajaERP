package com.procobajaerp.backend.financeiro.service;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.procobajaerp.backend.equipe.domain.Subsistema;
import com.procobajaerp.backend.equipe.domain.Usuario;
import com.procobajaerp.backend.equipe.service.CatalogoEquipeService;
import com.procobajaerp.backend.financeiro.domain.CategoriaFinanceira;
import com.procobajaerp.backend.financeiro.domain.Compra;
import com.procobajaerp.backend.financeiro.domain.EscopoCompra;
import com.procobajaerp.backend.financeiro.domain.HistoricoSolicitacaoCompra;
import com.procobajaerp.backend.financeiro.domain.MovimentacaoFinanceira;
import com.procobajaerp.backend.financeiro.domain.OrcamentoCompra;
import com.procobajaerp.backend.financeiro.domain.OrcamentoItem;
import com.procobajaerp.backend.financeiro.domain.PoliticaFinanceira;
import com.procobajaerp.backend.financeiro.domain.PrevisaoFinanceira;
import com.procobajaerp.backend.financeiro.domain.RevisaoSolicitacaoCompra;
import com.procobajaerp.backend.financeiro.domain.RevisaoSubsistema;
import com.procobajaerp.backend.financeiro.domain.SituacaoMovimentacao;
import com.procobajaerp.backend.financeiro.domain.SituacaoPrevisaoFinanceira;
import com.procobajaerp.backend.financeiro.domain.SolicitacaoCompra;
import com.procobajaerp.backend.financeiro.domain.StatusCompra;
import com.procobajaerp.backend.financeiro.domain.TipoMovimentacao;
import com.procobajaerp.backend.financeiro.domain.ValoresBrl;
import com.procobajaerp.backend.financeiro.dto.CancelarRegistroFinanceiroRequisicao;
import com.procobajaerp.backend.financeiro.dto.CapacidadesCompraResposta;
import com.procobajaerp.backend.financeiro.dto.CompraDetalheResposta;
import com.procobajaerp.backend.financeiro.dto.CompraResumoResposta;
import com.procobajaerp.backend.financeiro.dto.DefinirPrevisaoPagamentoRequisicao;
import com.procobajaerp.backend.financeiro.dto.EventoResumo;
import com.procobajaerp.backend.financeiro.dto.FornecedorResumo;
import com.procobajaerp.backend.financeiro.dto.MovimentacaoResposta;
import com.procobajaerp.backend.financeiro.dto.OrcamentoResposta;
import com.procobajaerp.backend.financeiro.dto.PrevisaoVinculadaResumo;
import com.procobajaerp.backend.financeiro.dto.RegistrarPagamentoCompraRequisicao;
import com.procobajaerp.backend.financeiro.dto.RegistrarReembolsoRequisicao;
import com.procobajaerp.backend.financeiro.dto.SubsistemaFinanceiroResumo;
import com.procobajaerp.backend.financeiro.repository.CompraRepository;
import com.procobajaerp.backend.financeiro.repository.HistoricoSolicitacaoCompraRepository;
import com.procobajaerp.backend.financeiro.repository.MovimentacaoFinanceiraRepository;
import com.procobajaerp.backend.financeiro.repository.OrcamentoCompraRepository;
import com.procobajaerp.backend.financeiro.repository.OrcamentoItemRepository;
import com.procobajaerp.backend.financeiro.repository.PrevisaoFinanceiraRepository;
import com.procobajaerp.backend.financeiro.repository.RevisaoSolicitacaoCompraRepository;
import com.procobajaerp.backend.financeiro.repository.RevisaoSubsistemaRepository;
import com.procobajaerp.backend.financeiro.repository.SolicitacaoCompraRepository;
import com.procobajaerp.backend.shared.AcessoNegadoException;
import com.procobajaerp.backend.shared.ConflitoException;
import com.procobajaerp.backend.shared.NaoEncontradoException;
import com.procobajaerp.backend.shared.RegraDeNegocioException;

/** Operação de Compras aprovadas, Previsão vinculada, cancelamento e Pagamento atômico (#142). */
@Service
@Transactional
public class CompraService {

    private final CompraRepository compras;
    private final SolicitacaoCompraRepository solicitacoes;
    private final RevisaoSolicitacaoCompraRepository revisoes;
    private final RevisaoSubsistemaRepository revisoesSubsistemas;
    private final OrcamentoCompraRepository orcamentos;
    private final OrcamentoItemRepository orcamentoItens;
    private final MovimentacaoFinanceiraRepository movimentacoes;
    private final PrevisaoFinanceiraRepository previsoes;
    private final HistoricoSolicitacaoCompraRepository historicos;
    private final CaixaFinanceiroService caixa;
    private final CatalogoEquipeService equipe;

    public CompraService(CompraRepository compras,
            SolicitacaoCompraRepository solicitacoes,
            RevisaoSolicitacaoCompraRepository revisoes,
            RevisaoSubsistemaRepository revisoesSubsistemas,
            OrcamentoCompraRepository orcamentos,
            OrcamentoItemRepository orcamentoItens,
            MovimentacaoFinanceiraRepository movimentacoes,
            PrevisaoFinanceiraRepository previsoes,
            HistoricoSolicitacaoCompraRepository historicos,
            CaixaFinanceiroService caixa,
            CatalogoEquipeService equipe) {
        this.compras = compras;
        this.solicitacoes = solicitacoes;
        this.revisoes = revisoes;
        this.revisoesSubsistemas = revisoesSubsistemas;
        this.orcamentos = orcamentos;
        this.orcamentoItens = orcamentoItens;
        this.movimentacoes = movimentacoes;
        this.previsoes = previsoes;
        this.historicos = historicos;
        this.caixa = caixa;
        this.equipe = equipe;
    }

    @Transactional(readOnly = true)
    public List<CompraResumoResposta> listar(Long atorId, StatusCompra status, Long subsistemaId, Long eventoId,
            Boolean somenteSemPagamento, LocalDate inicio, LocalDate fim) {
        exigirFinanceiro(atorId);
        if (inicio != null && fim != null && inicio.isAfter(fim)) {
            throw new RegraDeNegocioException(
                    "A data inicial não pode ser posterior à data final.",
                    Map.of("codigo", "PERIODO_INVALIDO", "erros", Map.of("inicio", "Início maior que fim.")));
        }

        List<Compra> todas = compras.findAllByOrderByIdDesc();
        if (todas.isEmpty()) {
            return List.of();
        }

        List<Long> compraIds = todas.stream().map(Compra::getId).toList();
        List<Long> solIds = todas.stream().map(Compra::getSolicitacaoId).distinct().toList();
        List<Long> orcIds = todas.stream().map(Compra::getOrcamentoEscolhidoId).filter(Objects::nonNull).distinct()
                .toList();

        Map<Long, SolicitacaoCompra> solicitacoesPorId = solicitacoes.findAllById(solIds).stream()
                .collect(Collectors.toMap(SolicitacaoCompra::getId, Function.identity()));
        Map<String, RevisaoSolicitacaoCompra> revisoesPorChave = revisoes.listarPorSolicitacoes(solIds).stream()
                .collect(Collectors.toMap(r -> r.getSolicitacaoId() + ":" + r.getNumeroRevisao(), Function.identity()));
        Map<String, List<Subsistema>> subsistemasPorChave = revisoesSubsistemas.listarPorSolicitacoes(solIds).stream()
                .collect(Collectors.groupingBy(
                        rs -> rs.getSolicitacaoId() + ":" + rs.getRevisaoSolicitacao(),
                        Collectors.mapping(RevisaoSubsistema::getSubsistema, Collectors.toList())));
        Map<Long, OrcamentoCompra> orcamentosPorId = orcIds.isEmpty() ? Map.of()
                : orcamentos.listarComFornecedorPorIds(orcIds).stream()
                        .collect(Collectors.toMap(OrcamentoCompra::getId, Function.identity()));
        Map<Long, MovimentacaoFinanceira> pagamentosAtivosPorCompra = movimentacoes
                .listarAtivasDasCompras(compraIds).stream()
                .collect(Collectors.toMap(MovimentacaoFinanceira::getCompraId, Function.identity(), (a, b) -> a));
        Map<Long, List<MovimentacaoFinanceira>> reembolsosAtivosPorCompra = movimentacoes
                .listarReembolsosAtivosDasCompras(compraIds).stream()
                .collect(Collectors.groupingBy(MovimentacaoFinanceira::getReembolsoDaCompraId));

        return todas.stream()
                .filter(c -> {
                    SolicitacaoCompra s = solicitacoesPorId.get(c.getSolicitacaoId());
                    if (s == null) {
                        return false;
                    }
                    if (status != null && s.getStatus() != status) {
                        return false;
                    }
                    if (Boolean.TRUE.equals(somenteSemPagamento) && c.getRealizadaEm() != null) {
                        return false;
                    }
                    String ch = c.getSolicitacaoId() + ":" + c.getRevisaoAprovada();
                    RevisaoSolicitacaoCompra rev = revisoesPorChave.get(ch);
                    List<Subsistema> subs = subsistemasPorChave.getOrDefault(ch, List.of());
                    if (subsistemaId != null && subs.stream().noneMatch(sub -> sub.getId().equals(subsistemaId))) {
                        return false;
                    }
                    if (eventoId != null && (rev == null || rev.getEvento() == null
                            || !rev.getEvento().getId().equals(eventoId))) {
                        return false;
                    }
                    MovimentacaoFinanceira pag = pagamentosAtivosPorCompra.get(c.getId());
                    LocalDate dataRef = pag != null ? pag.getDataMovimentacao()
                            : (c.getDataPrevistaPagamento() != null ? c.getDataPrevistaPagamento()
                                    : s.getCriadaEm().toLocalDate());
                    if (inicio != null && dataRef.isBefore(inicio)) {
                        return false;
                    }
                    if (fim != null && dataRef.isAfter(fim)) {
                        return false;
                    }
                    return true;
                })
                .map(c -> {
                    SolicitacaoCompra s = solicitacoesPorId.get(c.getSolicitacaoId());
                    String ch = c.getSolicitacaoId() + ":" + c.getRevisaoAprovada();
                    RevisaoSolicitacaoCompra rev = revisoesPorChave.get(ch);
                    List<Subsistema> subs = subsistemasPorChave.getOrDefault(ch, List.of());
                    OrcamentoCompra orc = c.getOrcamentoEscolhidoId() == null ? null
                            : orcamentosPorId.get(c.getOrcamentoEscolhidoId());
                    MovimentacaoFinanceira pag = pagamentosAtivosPorCompra.get(c.getId());
                    List<MovimentacaoFinanceira> reemb = reembolsosAtivosPorCompra.getOrDefault(c.getId(), List.of());

                    long valorAprovado = orc == null ? 0L : ValoresBrl.paraCentavos(orc.getValorTotal());
                    Long valorPago = pag == null ? null : ValoresBrl.paraCentavos(pag.getValor());
                    long totalReemb = reemb.stream().mapToLong(m -> ValoresBrl.paraCentavos(m.getValor())).sum();
                    long custoLiquido = valorPago == null ? 0L : valorPago - totalReemb;
                    return new CompraResumoResposta(
                            c.getId(),
                            s.getId(),
                            rev != null ? rev.getTituloSnapshot() : s.getTitulo(),
                            s.getStatus(),
                            c.getRevisaoAprovada(),
                            c.getRevisaoAprovada() != s.getRevisaoAtual() && s.getStatus() != StatusCompra.CANCELADA,
                            rev != null ? rev.getEscopoSnapshot() : s.getEscopo(),
                            (rev != null ? rev.getEscopoSnapshot() : s.getEscopo()) == EscopoCompra.SUBSISTEMAS
                                    && subs.size() > 1,
                            subs.stream().map(SubsistemaFinanceiroResumo::de).toList(),
                            rev == null ? null : EventoResumo.de(rev.getEvento()),
                            orc == null ? null : FornecedorResumo.de(orc.getFornecedor()),
                            valorAprovado,
                            valorPago,
                            totalReemb,
                            custoLiquido,
                            c.getDataPrevistaPagamento(),
                            c.getRealizadaEm(),
                            capacidades(c, s, pag));
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public CompraDetalheResposta buscar(Long atorId, Long compraId) {
        exigirFinanceiro(atorId);
        Compra compra = compras.findById(compraId)
                .orElseThrow(() -> new NaoEncontradoException("Compra não encontrada."));
        SolicitacaoCompra solicitacao = solicitacoes.buscarCompleta(compra.getSolicitacaoId())
                .orElseThrow(() -> new NaoEncontradoException("Solicitação da Compra não encontrada."));
        return montarDetalhe(compra, solicitacao);
    }

    public CompraDetalheResposta definirPrevisaoPagamento(Long atorId, Long compraId,
            DefinirPrevisaoPagamentoRequisicao dados) {
        Usuario ator = exigirFinanceiro(atorId);
        Compra compra = compras.travar(compraId)
                .orElseThrow(() -> new NaoEncontradoException("Compra não encontrada."));
        SolicitacaoCompra solicitacao = solicitacoes.travar(compra.getSolicitacaoId())
                .orElseThrow(() -> new NaoEncontradoException("Solicitação da Compra não encontrada."));

        exigirCompraDisponivelParaPrevisaoOuPagamento(compra, solicitacao);
        CategoriaFinanceira categoria = caixa.exigirCategoriaAtivaCompativel(dados.categoriaId(),
                TipoMovimentacao.SAIDA);

        RevisaoSolicitacaoCompra revAprovada = buscarRevisaoAprovada(compra);
        OrcamentoCompra orcamentoEscolhido = buscarOrcamentoEscolhido(compra);
        OffsetDateTime agora = OffsetDateTime.now();
        compra.definirPrevisaoPagamento(dados.dataPrevistaPagamento(), normalizar(dados.observacoes()));
        compras.flush();

        String descricao = limitar255("Previsão Compra #" + compra.getId() + " · " + revAprovada.getTituloSnapshot());
        PrevisaoFinanceira existente = previsoes
                .buscarPorCompraNaoCancelada(compra.getId(), SituacaoPrevisaoFinanceira.CANCELADA)
                .orElse(null);
        if (existente == null) {
            previsoes.saveAndFlush(new PrevisaoFinanceira(
                    descricao,
                    TipoMovimentacao.SAIDA,
                    categoria,
                    orcamentoEscolhido.getValorTotal(),
                    dados.dataPrevistaPagamento(),
                    compra.getSolicitacaoId(),
                    compra.getId(),
                    revAprovada.getEvento(),
                    ator,
                    agora));
        } else {
            existente.atualizarParaCompra(
                    descricao,
                    categoria,
                    orcamentoEscolhido.getValorTotal(),
                    dados.dataPrevistaPagamento(),
                    revAprovada.getEvento(),
                    agora);
            previsoes.flush();
        }
        return montarDetalhe(compra, solicitacao);
    }

    public CompraDetalheResposta cancelarCompra(Long atorId, Long compraId,
            CancelarRegistroFinanceiroRequisicao dados) {
        Usuario ator = exigirFinanceiro(atorId);
        Compra compra = compras.travar(compraId)
                .orElseThrow(() -> new NaoEncontradoException("Compra não encontrada."));
        SolicitacaoCompra solicitacao = solicitacoes.travar(compra.getSolicitacaoId())
                .orElseThrow(() -> new NaoEncontradoException("Solicitação da Compra não encontrada."));

        if (solicitacao.getStatus() == StatusCompra.CANCELADA) {
            throw new ConflitoException("Esta Compra já foi cancelada.");
        }
        if (solicitacao.getStatus() == StatusCompra.REALIZADA_PAGA
                || compra.getRealizadaEm() != null
                || movimentacoes.buscarAtivaDaCompra(compraId).isPresent()) {
            throw new ConflitoException(
                    "Compras já pagas não podem ser canceladas diretamente; corrija o Pagamento ou registre Reembolso.");
        }
        if (solicitacao.getStatus() != StatusCompra.APROVADA) {
            throw new ConflitoException(
                    "Apenas Compras com Solicitação APROVADA podem ser canceladas por esta operação.",
                    Map.of("statusAtual", solicitacao.getStatus().name()));
        }

        OffsetDateTime agora = OffsetDateTime.now();
        String motivo = dados.motivo().strip();
        solicitacao.cancelar(agora);
        historicos.saveAndFlush(new HistoricoSolicitacaoCompra(
                solicitacao.getId(), compra.getRevisaoAprovada(), StatusCompra.APROVADA, StatusCompra.CANCELADA,
                motivo, ator, agora));

        previsoes.buscarPorCompraNaoCancelada(compra.getId(), SituacaoPrevisaoFinanceira.CANCELADA)
                .ifPresent(prev -> {
                    prev.cancelar(ator, agora, motivo);
                    previsoes.flush();
                });

        return montarDetalhe(compra, solicitacao);
    }

    public CompraDetalheResposta registrarPagamento(Long atorId, Long compraId,
            RegistrarPagamentoCompraRequisicao dados) {
        Usuario ator = exigirFinanceiro(atorId);
        Compra compra = compras.travar(compraId)
                .orElseThrow(() -> new NaoEncontradoException("Compra não encontrada."));
        SolicitacaoCompra solicitacao = solicitacoes.travar(compra.getSolicitacaoId())
                .orElseThrow(() -> new NaoEncontradoException("Solicitação da Compra não encontrada."));

        exigirCompraDisponivelParaPrevisaoOuPagamento(compra, solicitacao);
        CategoriaFinanceira categoria = caixa.exigirCategoriaAtivaCompativel(dados.categoriaId(),
                TipoMovimentacao.SAIDA);

        OrcamentoCompra orcamentoEscolhido = buscarOrcamentoEscolhido(compra);
        long valorAprovado = ValoresBrl.paraCentavos(orcamentoEscolhido.getValorTotal());
        long valorEfetivo = dados.valorEfetivoCentavos();

        if (dados.fornecedorId() != null && !dados.fornecedorId().equals(orcamentoEscolhido.getFornecedor().getId())) {
            throw new RegraDeNegocioException(
                    "O Fornecedor do Pagamento difere do Orçamento aprovado. Prepare e aprove uma nova Revisão.",
                    Map.of(
                            "codigo", "EXIGE_NOVA_REVISAO",
                            "fornecedorAprovadoId", orcamentoEscolhido.getFornecedor().getId(),
                            "fornecedorInformadoId", dados.fornecedorId(),
                            "erros", Map.of("fornecedorId", "Troca de Fornecedor exige nova Revisão.")));
        }

        if (valorEfetivo > valorAprovado) {
            throw new RegraDeNegocioException(
                    "O valor efetivo com frete (" + ValoresBrl.formatarBrl(valorEfetivo)
                            + ") excede o Orçamento aprovado (" + ValoresBrl.formatarBrl(valorAprovado)
                            + "). Prepare e aprove uma nova Revisão.",
                    Map.of(
                            "codigo", "EXIGE_NOVA_REVISAO",
                            "valorAprovadoCentavos", valorAprovado,
                            "valorInformadoCentavos", valorEfetivo,
                            "erros", Map.of("valorEfetivoCentavos", "Acima do valor aprovado; exige nova Revisão.")));
        }

        String observacao = normalizar(dados.observacao());
        if (valorEfetivo < valorAprovado && observacao == null) {
            throw new RegraDeNegocioException(
                    "Pagamento com desconto em relação ao Orçamento aprovado exige justificativa em observação.",
                    Map.of(
                            "codigo", "OBSERVACAO_OBRIGATORIA_DESCONTO",
                            "valorAprovadoCentavos", valorAprovado,
                            "valorInformadoCentavos", valorEfetivo,
                            "erros", Map.of("observacao", "Explique o desconto obtido nesta Compra.")));
        }

        RevisaoSolicitacaoCompra revAprovada = buscarRevisaoAprovada(compra);
        OffsetDateTime agora = OffsetDateTime.now();
        compra.registrarPagamento(agora, dados.referenciaPagamento().strip(), observacao);
        compras.flush();

        solicitacao.atualizarStatus(StatusCompra.REALIZADA_PAGA, agora);
        historicos.saveAndFlush(new HistoricoSolicitacaoCompra(
                solicitacao.getId(), compra.getRevisaoAprovada(), StatusCompra.APROVADA, StatusCompra.REALIZADA_PAGA,
                observacao, ator, agora));

        String descricaoSaida = "Pagamento Compra #" + compra.getId() + " · "
                + orcamentoEscolhido.getFornecedor().getNome();
        MovimentacaoFinanceira saida = movimentacoes.saveAndFlush(new MovimentacaoFinanceira(
                TipoMovimentacao.SAIDA,
                categoria,
                ValoresBrl.deCentavos(valorEfetivo),
                descricaoSaida,
                dados.dataPagamento(),
                compra.getId(),
                null,
                revAprovada.getEvento(),
                ator,
                agora));

        previsoes.buscarPorCompraNaoCancelada(compra.getId(), SituacaoPrevisaoFinanceira.CANCELADA)
                .ifPresent(prev -> {
                    if (prev.getSituacao() == SituacaoPrevisaoFinanceira.PENDENTE) {
                        prev.realizar(saida.getId(), agora);
                        previsoes.flush();
                    }
                });

        return montarDetalhe(compra, solicitacao);
    }

    public CompraDetalheResposta cancelarPagamento(Long atorId, Long compraId,
            CancelarRegistroFinanceiroRequisicao dados) {
        Usuario ator = exigirFinanceiro(atorId);
        Compra compra = compras.travar(compraId)
                .orElseThrow(() -> new NaoEncontradoException("Compra não encontrada."));
        SolicitacaoCompra solicitacao = solicitacoes.travar(compra.getSolicitacaoId())
                .orElseThrow(() -> new NaoEncontradoException("Solicitação da Compra não encontrada."));

        MovimentacaoFinanceira pagamentoAtivo = movimentacoes.buscarAtivaDaCompra(compraId).orElse(null);
        if (solicitacao.getStatus() != StatusCompra.REALIZADA_PAGA || pagamentoAtivo == null) {
            throw new ConflitoException(
                    "Esta Compra não possui Pagamento ativo para correção.",
                    Map.of("statusAtual", solicitacao.getStatus().name()));
        }

        boolean temReembolsoAtivo = movimentacoes.listarReembolsosDaCompra(compraId).stream()
                .anyMatch(m -> m.getSituacao() == SituacaoMovimentacao.ATIVA);
        if (temReembolsoAtivo) {
            throw new ConflitoException(
                    "Esta Compra possui Reembolsos ativos vinculados. Cancele os Reembolsos antes de cancelar o Pagamento original.",
                    Map.of("codigo", "REEMBOLSO_ATIVO_EXISTENTE"));
        }

        OffsetDateTime agora = OffsetDateTime.now();
        String motivo = dados.motivo().strip();
        previsoes.findByMovimentacaoEfetivaId(pagamentoAtivo.getId()).ifPresent(prev -> {
            prev.reabrirPendente(agora);
            previsoes.flush();
        });

        pagamentoAtivo.cancelar(ator, agora, motivo);
        movimentacoes.flush();

        compra.estornarPagamento();
        compras.flush();

        solicitacao.atualizarStatus(StatusCompra.APROVADA, agora);
        historicos.saveAndFlush(new HistoricoSolicitacaoCompra(
                solicitacao.getId(), compra.getRevisaoAprovada(), StatusCompra.REALIZADA_PAGA, StatusCompra.APROVADA,
                motivo, ator, agora));

        return montarDetalhe(compra, solicitacao);
    }

    public CompraDetalheResposta registrarReembolso(Long atorId, Long compraId, RegistrarReembolsoRequisicao dados) {
        Usuario ator = exigirFinanceiro(atorId);
        Compra compra = compras.travar(compraId)
                .orElseThrow(() -> new NaoEncontradoException("Compra não encontrada."));
        SolicitacaoCompra solicitacao = solicitacoes.travar(compra.getSolicitacaoId())
                .orElseThrow(() -> new NaoEncontradoException("Solicitação da Compra não encontrada."));

        MovimentacaoFinanceira pagamentoAtivo = movimentacoes.buscarAtivaDaCompra(compraId).orElse(null);
        if (solicitacao.getStatus() != StatusCompra.REALIZADA_PAGA || pagamentoAtivo == null) {
            throw new ConflitoException(
                    "Reembolso só pode ser registrado para Compra paga com Saída ativa.",
                    Map.of("statusAtual", solicitacao.getStatus().name()));
        }

        CategoriaFinanceira categoria = caixa.exigirCategoriaAtivaCompativel(dados.categoriaId(),
                TipoMovimentacao.ENTRADA);
        long valorPago = ValoresBrl.paraCentavos(pagamentoAtivo.getValor());
        long jaReembolsado = movimentacoes.listarReembolsosDaCompra(compraId).stream()
                .filter(m -> m.getSituacao() == SituacaoMovimentacao.ATIVA)
                .mapToLong(m -> ValoresBrl.paraCentavos(m.getValor()))
                .sum();
        long limiteDisponivel = Math.max(0L, valorPago - jaReembolsado);
        long valorInformado = dados.valorCentavos();

        if (jaReembolsado + valorInformado > valorPago) {
            throw new RegraDeNegocioException(
                    "A soma dos Reembolsos (" + ValoresBrl.formatarBrl(jaReembolsado + valorInformado)
                            + ") excede o valor efetivamente pago na Compra (" + ValoresBrl.formatarBrl(valorPago)
                            + ").",
                    Map.of(
                            "codigo", "REEMBOLSO_EXCEDE_VALOR_PAGO",
                            "valorEfetivoPagoCentavos", valorPago,
                            "totalJaReembolsadoCentavos", jaReembolsado,
                            "limiteDisponivelCentavos", limiteDisponivel,
                            "valorInformadoCentavos", valorInformado,
                            "erros", Map.of("valorCentavos", "O limite disponível para Reembolso nesta Compra é "
                                    + ValoresBrl.formatarBrl(limiteDisponivel) + ".")));
        }

        RevisaoSolicitacaoCompra revAprovada = buscarRevisaoAprovada(compra);
        movimentacoes.saveAndFlush(new MovimentacaoFinanceira(
                TipoMovimentacao.ENTRADA,
                categoria,
                ValoresBrl.deCentavos(valorInformado),
                dados.descricao().strip(),
                dados.dataMovimentacao(),
                null,
                compra.getId(),
                revAprovada.getEvento(),
                ator,
                OffsetDateTime.now()));

        return montarDetalhe(compra, solicitacao);
    }

    private void exigirCompraDisponivelParaPrevisaoOuPagamento(Compra compra, SolicitacaoCompra solicitacao) {
        if (solicitacao.getStatus() == StatusCompra.REALIZADA_PAGA
                || compra.getRealizadaEm() != null
                || movimentacoes.buscarAtivaDaCompra(compra.getId()).isPresent()) {
            throw new ConflitoException(
                    "Esta Compra já possui Pagamento ativo registrado.",
                    Map.of("codigo", "PAGAMENTO_JA_REGISTRADO", "statusAtual", solicitacao.getStatus().name()));
        }
        if (solicitacao.getStatus() == StatusCompra.CANCELADA) {
            throw new ConflitoException(
                    "Esta Compra foi cancelada e não aceita Pagamento nem Previsão.",
                    Map.of("codigo", "COMPRA_CANCELADA", "statusAtual", solicitacao.getStatus().name()));
        }
        if (solicitacao.getStatus() != StatusCompra.APROVADA
                || compra.getRevisaoAprovada() != solicitacao.getRevisaoAtual()) {
            throw new ConflitoException(
                    "A Compra está suspensa aguardando conclusão e aprovação da Revisão atual (#"
                            + solicitacao.getRevisaoAtual() + ").",
                    Map.of("codigo", "COMPRA_SUSPENSA_POR_REABERTURA",
                            "statusAtual", solicitacao.getStatus().name()));
        }
    }

    private CompraDetalheResposta montarDetalhe(Compra compra, SolicitacaoCompra solicitacao) {
        RevisaoSolicitacaoCompra revAprovada = buscarRevisaoAprovada(compra);
        List<Subsistema> subsistemas = revisoesSubsistemas.listarPorSolicitacao(compra.getSolicitacaoId()).stream()
                .filter(rs -> rs.getRevisaoSolicitacao() == compra.getRevisaoAprovada())
                .map(RevisaoSubsistema::getSubsistema)
                .toList();
        OrcamentoCompra orcamentoEscolhido = buscarOrcamentoEscolhido(compra);
        Set<Long> itemIds = orcamentoItens.findByIdOrcamentoIdIn(List.of(orcamentoEscolhido.getId())).stream()
                .map(OrcamentoItem::getItemId)
                .collect(Collectors.toSet());

        OrcamentoResposta orcamentoDto = new OrcamentoResposta(
                orcamentoEscolhido.getId(),
                FornecedorResumo.de(orcamentoEscolhido.getFornecedor()),
                orcamentoEscolhido.getLinkOrcamento(),
                ValoresBrl.paraCentavos(orcamentoEscolhido.getValorTotal()),
                orcamentoEscolhido.getMoeda(),
                orcamentoEscolhido.getDataCotacao(),
                orcamentoEscolhido.getObservacoes(),
                itemIds.stream().sorted().toList(),
                true);

        MovimentacaoFinanceira pagamentoAtivo = movimentacoes.buscarAtivaDaCompra(compra.getId()).orElse(null);
        PrevisaoFinanceira previsao = previsoes
                .buscarPorCompraNaoCancelada(compra.getId(), SituacaoPrevisaoFinanceira.CANCELADA)
                .orElse(null);
        List<MovimentacaoFinanceira> reembolsosLista = movimentacoes.listarReembolsosDaCompra(compra.getId());
        List<MovimentacaoResposta> reembolsosDto = reembolsosLista.stream().map(MovimentacaoResposta::de).toList();

        long valorPago = pagamentoAtivo == null ? 0L : ValoresBrl.paraCentavos(pagamentoAtivo.getValor());
        long totalReembAtivos = reembolsosLista.stream()
                .filter(m -> m.getSituacao() == SituacaoMovimentacao.ATIVA)
                .mapToLong(m -> ValoresBrl.paraCentavos(m.getValor()))
                .sum();
        long saldoReembolsavel = pagamentoAtivo == null ? 0L : Math.max(0L, valorPago - totalReembAtivos);
        long custoLiquido = pagamentoAtivo == null ? 0L : valorPago - totalReembAtivos;

        return new CompraDetalheResposta(
                compra.getId(),
                solicitacao.getId(),
                revAprovada.getTituloSnapshot(),
                solicitacao.getStatus(),
                compra.getRevisaoAprovada(),
                compra.getRevisaoAprovada() != solicitacao.getRevisaoAtual()
                        && solicitacao.getStatus() != StatusCompra.CANCELADA,
                EventoResumo.de(revAprovada.getEvento()),
                subsistemas.stream().map(SubsistemaFinanceiroResumo::de).toList(),
                revAprovada.getEscopoSnapshot() == EscopoCompra.SUBSISTEMAS && subsistemas.size() > 1,
                orcamentoDto,
                compra.getDataPrevistaPagamento(),
                compra.getRealizadaEm(),
                compra.getReferenciaPagamento(),
                compra.getObservacoes(),
                pagamentoAtivo == null ? null : MovimentacaoResposta.de(pagamentoAtivo),
                previsao == null ? null : PrevisaoVinculadaResumo.de(previsao),
                reembolsosDto,
                totalReembAtivos,
                saldoReembolsavel,
                custoLiquido,
                capacidades(compra, solicitacao, pagamentoAtivo));
    }

    private static CapacidadesCompraResposta capacidades(Compra compra, SolicitacaoCompra solicitacao,
            MovimentacaoFinanceira pagamentoAtivo) {
        boolean podeOperarAprovada = solicitacao.getStatus() == StatusCompra.APROVADA
                && compra.getRevisaoAprovada() == solicitacao.getRevisaoAtual()
                && compra.getRealizadaEm() == null
                && pagamentoAtivo == null;
        boolean podeOperarPaga = solicitacao.getStatus() == StatusCompra.REALIZADA_PAGA
                && compra.getRealizadaEm() != null
                && pagamentoAtivo != null;
        return new CapacidadesCompraResposta(
                podeOperarAprovada,
                podeOperarAprovada,
                podeOperarAprovada,
                podeOperarPaga,
                podeOperarPaga);
    }

    private RevisaoSolicitacaoCompra buscarRevisaoAprovada(Compra compra) {
        return revisoes.buscarRevisao(compra.getSolicitacaoId(), compra.getRevisaoAprovada())
                .orElseThrow(() -> new NaoEncontradoException("Revisão aprovada da Compra não encontrada."));
    }

    private OrcamentoCompra buscarOrcamentoEscolhido(Compra compra) {
        if (compra.getOrcamentoEscolhidoId() == null) {
            throw new ConflitoException("Compra sem Orçamento aprovado vinculado.");
        }
        return orcamentos.buscarDaRevisao(compra.getOrcamentoEscolhidoId(), compra.getSolicitacaoId(),
                compra.getRevisaoAprovada())
                .orElseThrow(() -> new NaoEncontradoException("Orçamento escolhido da Compra não encontrado."));
    }

    private Usuario exigirFinanceiro(Long atorId) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        if (!PoliticaFinanceira.isFinanceiro(ator)) {
            throw new AcessoNegadoException(
                    "Apenas Capitão ou Gestor Financeiro pode consultar ou operar Compras e Pagamentos.");
        }
        return ator;
    }

    private static String normalizar(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }

    private static String limitar255(String texto) {
        return texto.length() <= 255 ? texto : texto.substring(0, 255);
    }
}
