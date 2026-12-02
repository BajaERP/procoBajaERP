package com.procobajaerp.backend.financeiro.service;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.procobajaerp.backend.equipe.domain.Subsistema;
import com.procobajaerp.backend.equipe.domain.Usuario;
import com.procobajaerp.backend.equipe.service.CatalogoEquipeService;
import com.procobajaerp.backend.financeiro.domain.Compra;
import com.procobajaerp.backend.financeiro.domain.EscopoCompra;
import com.procobajaerp.backend.financeiro.domain.MovimentacaoFinanceira;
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
import com.procobajaerp.backend.financeiro.dto.GastoSubsistemaItem;
import com.procobajaerp.backend.financeiro.dto.ItemRelatorioGasto;
import com.procobajaerp.backend.financeiro.dto.RelatorioGastosResposta;
import com.procobajaerp.backend.financeiro.dto.ResumoCaixaResposta;
import com.procobajaerp.backend.financeiro.dto.SubsistemaFinanceiroResumo;
import com.procobajaerp.backend.financeiro.repository.CompraRepository;
import com.procobajaerp.backend.financeiro.repository.MovimentacaoFinanceiraRepository;
import com.procobajaerp.backend.financeiro.repository.PrevisaoFinanceiraRepository;
import com.procobajaerp.backend.financeiro.repository.RevisaoSolicitacaoCompraRepository;
import com.procobajaerp.backend.financeiro.repository.RevisaoSubsistemaRepository;
import com.procobajaerp.backend.financeiro.repository.SolicitacaoCompraRepository;
import com.procobajaerp.backend.shared.AcessoNegadoException;
import com.procobajaerp.backend.shared.RegraDeNegocioException;

/** Consultas consolidadas de saldo efetivo, Previsão de caixa e relatório de gastos (#170). */
@Service
@Transactional(readOnly = true)
public class RelatorioFinanceiroService {

    private final MovimentacaoFinanceiraRepository movimentacoes;
    private final PrevisaoFinanceiraRepository previsoes;
    private final CompraRepository compras;
    private final SolicitacaoCompraRepository solicitacoes;
    private final RevisaoSolicitacaoCompraRepository revisoes;
    private final RevisaoSubsistemaRepository revisoesSubsistemas;
    private final CatalogoEquipeService equipe;

    public RelatorioFinanceiroService(MovimentacaoFinanceiraRepository movimentacoes,
            PrevisaoFinanceiraRepository previsoes,
            CompraRepository compras,
            SolicitacaoCompraRepository solicitacoes,
            RevisaoSolicitacaoCompraRepository revisoes,
            RevisaoSubsistemaRepository revisoesSubsistemas,
            CatalogoEquipeService equipe) {
        this.movimentacoes = movimentacoes;
        this.previsoes = previsoes;
        this.compras = compras;
        this.solicitacoes = solicitacoes;
        this.revisoes = revisoes;
        this.revisoesSubsistemas = revisoesSubsistemas;
        this.equipe = equipe;
    }

    public ResumoCaixaResposta resumoCaixa(Long atorId) {
        exigirFinanceiro(atorId);

        List<MovimentacaoFinanceira> ativas = movimentacoes.listarCompletas().stream()
                .filter(m -> m.getSituacao() == SituacaoMovimentacao.ATIVA)
                .toList();
        long entradasAtivas = ativas.stream()
                .filter(m -> m.getTipo() == TipoMovimentacao.ENTRADA)
                .mapToLong(m -> ValoresBrl.paraCentavos(m.getValor()))
                .sum();
        long saidasAtivas = ativas.stream()
                .filter(m -> m.getTipo() == TipoMovimentacao.SAIDA)
                .mapToLong(m -> ValoresBrl.paraCentavos(m.getValor()))
                .sum();
        long saldoEfetivo = entradasAtivas - saidasAtivas;

        List<PrevisaoFinanceira> pendentes = previsoes.listarCompletas().stream()
                .filter(p -> p.getSituacao() == SituacaoPrevisaoFinanceira.PENDENTE)
                .toList();
        long entradasPendentes = pendentes.stream()
                .filter(p -> p.getTipo() == TipoMovimentacao.ENTRADA)
                .mapToLong(p -> ValoresBrl.paraCentavos(p.getValorEstimado()))
                .sum();
        long saidasPendentes = pendentes.stream()
                .filter(p -> p.getTipo() == TipoMovimentacao.SAIDA)
                .mapToLong(p -> ValoresBrl.paraCentavos(p.getValorEstimado()))
                .sum();
        long saldoPrevisto = entradasPendentes - saidasPendentes;

        List<SolicitacaoCompra> todasSolicitacoes = solicitacoes.findAll();
        long aguardandoAprovacao = todasSolicitacoes.stream()
                .filter(s -> s.getStatus() == StatusCompra.AGUARDANDO_APROVACAO)
                .count();
        long aprovadasAguardandoPagamento = todasSolicitacoes.stream()
                .filter(s -> s.getStatus() == StatusCompra.APROVADA)
                .count();
        boolean gestorFinanceiroAusente = equipe.listarUsuariosCompletos().stream()
                .noneMatch(Usuario::isGestorFinanceiro);

        return new ResumoCaixaResposta(
                saldoEfetivo,
                entradasAtivas,
                saidasAtivas,
                saldoPrevisto,
                entradasPendentes,
                saidasPendentes,
                saldoEfetivo + saldoPrevisto,
                !ativas.isEmpty(),
                !pendentes.isEmpty(),
                aguardandoAprovacao,
                aprovadasAguardandoPagamento,
                gestorFinanceiroAusente,
                OffsetDateTime.now());
    }

    public RelatorioGastosResposta relatorioGastos(Long atorId, LocalDate inicio, LocalDate fim, Long subsistemaId,
            Long eventoId) {
        exigirFinanceiro(atorId);
        if (inicio != null && fim != null && inicio.isAfter(fim)) {
            throw new RegraDeNegocioException(
                    "A data inicial não pode ser posterior à data final.",
                    Map.of("codigo", "PERIODO_INVALIDO", "erros", Map.of("inicio", "Início maior que fim.")));
        }

        List<MovimentacaoFinanceira> saidasFiltradas = movimentacoes.listarCompletas().stream()
                .filter(m -> m.getSituacao() == SituacaoMovimentacao.ATIVA)
                .filter(m -> m.getTipo() == TipoMovimentacao.SAIDA)
                .filter(m -> eventoId == null || (m.getEvento() != null && m.getEvento().getId().equals(eventoId)))
                .filter(m -> inicio == null || !m.getDataMovimentacao().isBefore(inicio))
                .filter(m -> fim == null || !m.getDataMovimentacao().isAfter(fim))
                .toList();

        List<Long> compraIds = saidasFiltradas.stream()
                .map(MovimentacaoFinanceira::getCompraId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, Compra> comprasPorId = compraIds.isEmpty() ? Map.of()
                : compras.findAllById(compraIds).stream()
                        .collect(Collectors.toMap(Compra::getId, Function.identity()));
        List<Long> solIds = comprasPorId.values().stream()
                .map(Compra::getSolicitacaoId)
                .distinct()
                .toList();
        Map<String, RevisaoSolicitacaoCompra> revisoesPorChave = solIds.isEmpty() ? Map.of()
                : revisoes.listarPorSolicitacoes(solIds).stream()
                        .collect(Collectors.toMap(
                                r -> r.getSolicitacaoId() + ":" + r.getNumeroRevisao(),
                                Function.identity()));
        Map<String, List<Subsistema>> subsistemasPorChave = solIds.isEmpty() ? Map.of()
                : revisoesSubsistemas.listarPorSolicitacoes(solIds).stream()
                        .collect(Collectors.groupingBy(
                                rs -> rs.getSolicitacaoId() + ":" + rs.getRevisaoSolicitacao(),
                                Collectors.mapping(RevisaoSubsistema::getSubsistema, Collectors.toList())));
        Map<Long, Long> reembolsadoPorCompra = compraIds.isEmpty() ? Map.of()
                : movimentacoes.listarReembolsosAtivosDasCompras(compraIds).stream()
                        .collect(Collectors.groupingBy(
                                MovimentacaoFinanceira::getReembolsoDaCompraId,
                                Collectors.summingLong(m -> ValoresBrl.paraCentavos(m.getValor()))));

        long totalEquipe = 0L;
        long gastosGerais = 0L;
        long totalComprasEquipe = 0L;
        Map<Long, AcumuladorSubsistema> acumuladorPorSubsistema = new LinkedHashMap<>();
        List<ItemRelatorioGasto> itens = new ArrayList<>();

        for (MovimentacaoFinanceira m : saidasFiltradas) {
            long valorBruto = ValoresBrl.paraCentavos(m.getValor());
            Compra compra = m.getCompraId() == null ? null : comprasPorId.get(m.getCompraId());

            if (compra == null) {
                if (subsistemaId != null) {
                    continue;
                }
                totalEquipe += valorBruto;
                gastosGerais += valorBruto;
                itens.add(new ItemRelatorioGasto(
                        m.getId(),
                        m.getOrigem(),
                        null,
                        null,
                        m.getDescricao(),
                        false,
                        EscopoCompra.GERAL,
                        List.of(),
                        valorBruto,
                        0L,
                        valorBruto,
                        m.getDataMovimentacao()));
                continue;
            }

            String ch = compra.getSolicitacaoId() + ":" + compra.getRevisaoAprovada();
            RevisaoSolicitacaoCompra rev = revisoesPorChave.get(ch);
            List<Subsistema> subs = subsistemasPorChave.getOrDefault(ch, List.of());
            EscopoCompra escopo = rev != null ? rev.getEscopoSnapshot()
                    : (subs.isEmpty() ? EscopoCompra.GERAL : EscopoCompra.SUBSISTEMAS);
            boolean compartilhada = escopo == EscopoCompra.SUBSISTEMAS && subs.size() > 1;

            if (subsistemaId != null && subs.stream().noneMatch(s -> s.getId().equals(subsistemaId))) {
                continue;
            }

            long reembolsado = reembolsadoPorCompra.getOrDefault(compra.getId(), 0L);
            long liquido = valorBruto - reembolsado;

            // Compra compartilhada contabilizada uma única vez no total da equipe, mesmo exibindo o valor integral em cada Subsistema.
            totalEquipe += liquido;
            totalComprasEquipe += liquido;
            if (escopo == EscopoCompra.GERAL || subs.isEmpty()) {
                gastosGerais += liquido;
            } else {
                for (Subsistema sub : subs) {
                    if (subsistemaId != null && !sub.getId().equals(subsistemaId)) {
                        continue;
                    }
                    AcumuladorSubsistema acc = acumuladorPorSubsistema.computeIfAbsent(
                            sub.getId(), id -> new AcumuladorSubsistema(SubsistemaFinanceiroResumo.de(sub)));
                    acc.totalCentavos += liquido;
                    acc.quantidadeCompras++;
                    acc.contemCompartilhadas |= compartilhada;
                }
            }

            List<SubsistemaFinanceiroResumo> subsDto = subs.stream()
                    .map(SubsistemaFinanceiroResumo::de)
                    .sorted(Comparator.comparing(SubsistemaFinanceiroResumo::nome, String.CASE_INSENSITIVE_ORDER))
                    .toList();
            itens.add(new ItemRelatorioGasto(
                    m.getId(),
                    m.getOrigem(),
                    compra.getId(),
                    compra.getSolicitacaoId(),
                    rev != null ? rev.getTituloSnapshot() : m.getDescricao(),
                    compartilhada,
                    escopo,
                    subsDto,
                    valorBruto,
                    reembolsado,
                    liquido,
                    m.getDataMovimentacao()));
        }

        List<GastoSubsistemaItem> porSubsistema = acumuladorPorSubsistema.values().stream()
                .map(a -> new GastoSubsistemaItem(a.subsistema, a.totalCentavos, a.quantidadeCompras,
                        a.contemCompartilhadas))
                .sorted(Comparator.comparing(g -> g.subsistema().nome(), String.CASE_INSENSITIVE_ORDER))
                .toList();

        return new RelatorioGastosResposta(
                inicio,
                fim,
                totalEquipe,
                gastosGerais,
                totalComprasEquipe,
                !itens.isEmpty(),
                porSubsistema,
                itens);
    }

    private Usuario exigirFinanceiro(Long atorId) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        if (!PoliticaFinanceira.isFinanceiro(ator)) {
            throw new AcessoNegadoException(
                    "Apenas Capitão ou Gestor Financeiro pode consultar saldo, Previsão de caixa e relatórios.");
        }
        return ator;
    }

    private static final class AcumuladorSubsistema {
        private final SubsistemaFinanceiroResumo subsistema;
        private long totalCentavos;
        private long quantidadeCompras;
        private boolean contemCompartilhadas;

        private AcumuladorSubsistema(SubsistemaFinanceiroResumo subsistema) {
            this.subsistema = subsistema;
        }
    }
}
