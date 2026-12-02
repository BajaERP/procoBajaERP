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
import com.procobajaerp.backend.financeiro.domain.EventoFinanceiroRef;
import com.procobajaerp.backend.financeiro.domain.MovimentacaoFinanceira;
import com.procobajaerp.backend.financeiro.domain.OrcamentoCompra;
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
import com.procobajaerp.backend.financeiro.dto.EventoResumo;
import com.procobajaerp.backend.financeiro.dto.GastoSubsistemaItem;
import com.procobajaerp.backend.financeiro.dto.ItemRelatorioGasto;
import com.procobajaerp.backend.financeiro.dto.RegistrosFinanceirosEventoResposta;
import com.procobajaerp.backend.financeiro.dto.RegistrosFinanceirosEventoResposta.CompraEventoResumo;
import com.procobajaerp.backend.financeiro.dto.RegistrosFinanceirosEventoResposta.MovimentacaoEventoResumo;
import com.procobajaerp.backend.financeiro.dto.RegistrosFinanceirosEventoResposta.PrevisaoEventoResumo;
import com.procobajaerp.backend.financeiro.dto.RegistrosFinanceirosEventoResposta.SolicitacaoEventoResumo;
import com.procobajaerp.backend.financeiro.dto.RegistrosFinanceirosEventoResposta.TotaisEventoFinanceiroResposta;
import com.procobajaerp.backend.financeiro.dto.RelatorioGastosResposta;
import com.procobajaerp.backend.financeiro.dto.ResumoCaixaResposta;
import com.procobajaerp.backend.financeiro.dto.SubsistemaFinanceiroResumo;
import com.procobajaerp.backend.financeiro.repository.CompraRepository;
import com.procobajaerp.backend.financeiro.repository.EventoFinanceiroRepository;
import com.procobajaerp.backend.financeiro.repository.MovimentacaoFinanceiraRepository;
import com.procobajaerp.backend.financeiro.repository.OrcamentoCompraRepository;
import com.procobajaerp.backend.financeiro.repository.PrevisaoFinanceiraRepository;
import com.procobajaerp.backend.financeiro.repository.RevisaoSolicitacaoCompraRepository;
import com.procobajaerp.backend.financeiro.repository.RevisaoSubsistemaRepository;
import com.procobajaerp.backend.financeiro.repository.SolicitacaoCompraRepository;
import com.procobajaerp.backend.shared.AcessoNegadoException;
import com.procobajaerp.backend.shared.NaoEncontradoException;
import com.procobajaerp.backend.shared.RegraDeNegocioException;

/** Consultas consolidadas de saldo efetivo, Previsão de caixa, gastos e registros por Evento (#170, #161). */
@Service
@Transactional(readOnly = true)
public class RelatorioFinanceiroService {

    private final MovimentacaoFinanceiraRepository movimentacoes;
    private final PrevisaoFinanceiraRepository previsoes;
    private final CompraRepository compras;
    private final SolicitacaoCompraRepository solicitacoes;
    private final RevisaoSolicitacaoCompraRepository revisoes;
    private final RevisaoSubsistemaRepository revisoesSubsistemas;
    private final OrcamentoCompraRepository orcamentos;
    private final EventoFinanceiroRepository eventos;
    private final CatalogoEquipeService equipe;

    public RelatorioFinanceiroService(MovimentacaoFinanceiraRepository movimentacoes,
            PrevisaoFinanceiraRepository previsoes,
            CompraRepository compras,
            SolicitacaoCompraRepository solicitacoes,
            RevisaoSolicitacaoCompraRepository revisoes,
            RevisaoSubsistemaRepository revisoesSubsistemas,
            OrcamentoCompraRepository orcamentos,
            EventoFinanceiroRepository eventos,
            CatalogoEquipeService equipe) {
        this.movimentacoes = movimentacoes;
        this.previsoes = previsoes;
        this.compras = compras;
        this.solicitacoes = solicitacoes;
        this.revisoes = revisoes;
        this.revisoesSubsistemas = revisoesSubsistemas;
        this.orcamentos = orcamentos;
        this.eventos = eventos;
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

    public RegistrosFinanceirosEventoResposta registrosPorEvento(Long atorId, Long eventoId,
            boolean incluirCancelados) {
        exigirFinanceiro(atorId);
        EventoFinanceiroRef evento = eventos.findById(eventoId)
                .orElseThrow(() -> new NaoEncontradoException("Evento não encontrado."));

        List<SolicitacaoCompra> todasSolicitacoes = solicitacoes.listarCompletas();
        List<SolicitacaoEventoResumo> solicitacoesDto = new ArrayList<>();
        List<CompraEventoResumo> comprasDto = new ArrayList<>();

        if (!todasSolicitacoes.isEmpty()) {
            List<Long> solIds = todasSolicitacoes.stream().map(SolicitacaoCompra::getId).toList();
            Map<String, RevisaoSolicitacaoCompra> revisoesPorChave = revisoes.listarPorSolicitacoes(solIds).stream()
                    .collect(Collectors.toMap(
                            r -> r.getSolicitacaoId() + ":" + r.getNumeroRevisao(),
                            Function.identity()));
            Map<String, List<Subsistema>> subsistemasPorChave = revisoesSubsistemas.listarPorSolicitacoes(solIds)
                    .stream()
                    .collect(Collectors.groupingBy(
                            rs -> rs.getSolicitacaoId() + ":" + rs.getRevisaoSolicitacao(),
                            Collectors.mapping(RevisaoSubsistema::getSubsistema, Collectors.toList())));
            List<Compra> todasCompras = compras.findAllByOrderByIdDesc();
            Map<Long, Compra> comprasPorSolicitacao = todasCompras.stream()
                    .collect(Collectors.toMap(Compra::getSolicitacaoId, Function.identity(), (a, b) -> a));

            List<Compra> comprasDoEvento = new ArrayList<>();
            Map<Long, SolicitacaoCompra> solPorId = todasSolicitacoes.stream()
                    .collect(Collectors.toMap(SolicitacaoCompra::getId, Function.identity()));

            for (SolicitacaoCompra s : todasSolicitacoes) {
                if (!incluirCancelados && s.getStatus() == StatusCompra.CANCELADA) {
                    continue;
                }
                String chAtual = s.getId() + ":" + s.getRevisaoAtual();
                RevisaoSolicitacaoCompra revAtual = revisoesPorChave.get(chAtual);
                Compra compra = comprasPorSolicitacao.get(s.getId());
                RevisaoSolicitacaoCompra revAprovada = compra == null ? null
                        : revisoesPorChave.get(s.getId() + ":" + compra.getRevisaoAprovada());

                boolean atualNoEvento = revAtual != null && revAtual.getEvento() != null
                        && revAtual.getEvento().getId().equals(eventoId);
                boolean aprovadaNoEvento = revAprovada != null && revAprovada.getEvento() != null
                        && revAprovada.getEvento().getId().equals(eventoId);

                if (atualNoEvento || aprovadaNoEvento) {
                    String chRef = atualNoEvento ? chAtual : (s.getId() + ":" + compra.getRevisaoAprovada());
                    RevisaoSolicitacaoCompra revRef = atualNoEvento ? revAtual : revAprovada;
                    List<SubsistemaFinanceiroResumo> subs = subsistemasPorChave.getOrDefault(chRef, List.of()).stream()
                            .map(SubsistemaFinanceiroResumo::de)
                            .sorted(Comparator.comparing(SubsistemaFinanceiroResumo::nome,
                                    String.CASE_INSENSITIVE_ORDER))
                            .toList();
                    solicitacoesDto.add(new SolicitacaoEventoResumo(
                            s.getId(),
                            revRef.getTituloSnapshot(),
                            s.getStatus(),
                            revRef.getEscopoSnapshot(),
                            subs));
                }
            }

            for (Compra c : todasCompras) {
                SolicitacaoCompra s = solPorId.get(c.getSolicitacaoId());
                if (s == null || (!incluirCancelados && s.getStatus() == StatusCompra.CANCELADA)) {
                    continue;
                }
                RevisaoSolicitacaoCompra revAprovada = revisoesPorChave.get(
                        c.getSolicitacaoId() + ":" + c.getRevisaoAprovada());
                if (revAprovada != null && revAprovada.getEvento() != null
                        && revAprovada.getEvento().getId().equals(eventoId)) {
                    comprasDoEvento.add(c);
                }
            }

            if (!comprasDoEvento.isEmpty()) {
                List<Long> compraIds = comprasDoEvento.stream().map(Compra::getId).toList();
                List<Long> orcIds = comprasDoEvento.stream().map(Compra::getOrcamentoEscolhidoId)
                        .filter(Objects::nonNull).distinct().toList();
                Map<Long, OrcamentoCompra> orcPorId = orcIds.isEmpty() ? Map.of()
                        : orcamentos.listarComFornecedorPorIds(orcIds).stream()
                                .collect(Collectors.toMap(OrcamentoCompra::getId, Function.identity()));
                Map<Long, MovimentacaoFinanceira> pagamentosAtivos = movimentacoes
                        .listarAtivasDasCompras(compraIds).stream()
                        .collect(Collectors.toMap(MovimentacaoFinanceira::getCompraId, Function.identity(),
                                (a, b) -> a));

                for (Compra c : comprasDoEvento) {
                    RevisaoSolicitacaoCompra revAprovada = revisoesPorChave.get(
                            c.getSolicitacaoId() + ":" + c.getRevisaoAprovada());
                    OrcamentoCompra orc = c.getOrcamentoEscolhidoId() == null ? null
                            : orcPorId.get(c.getOrcamentoEscolhidoId());
                    MovimentacaoFinanceira pag = pagamentosAtivos.get(c.getId());
                    comprasDto.add(new CompraEventoResumo(
                            c.getId(),
                            c.getSolicitacaoId(),
                            revAprovada.getTituloSnapshot(),
                            orc == null ? 0L : ValoresBrl.paraCentavos(orc.getValorTotal()),
                            pag == null ? null : ValoresBrl.paraCentavos(pag.getValor()),
                            c.getRealizadaEm()));
                }
            }
        }

        List<MovimentacaoFinanceira> movsEvento = movimentacoes.listarPorEvento(eventoId);
        long entradasAtivas = movsEvento.stream()
                .filter(m -> m.getSituacao() == SituacaoMovimentacao.ATIVA && m.getTipo() == TipoMovimentacao.ENTRADA)
                .mapToLong(m -> ValoresBrl.paraCentavos(m.getValor()))
                .sum();
        long saidasAtivas = movsEvento.stream()
                .filter(m -> m.getSituacao() == SituacaoMovimentacao.ATIVA && m.getTipo() == TipoMovimentacao.SAIDA)
                .mapToLong(m -> ValoresBrl.paraCentavos(m.getValor()))
                .sum();
        List<MovimentacaoEventoResumo> movsDto = movsEvento.stream()
                .filter(m -> incluirCancelados || m.getSituacao() == SituacaoMovimentacao.ATIVA)
                .map(m -> new MovimentacaoEventoResumo(
                        m.getId(),
                        m.getTipo(),
                        m.getOrigem(),
                        m.getSituacao(),
                        ValoresBrl.paraCentavos(m.getValor()),
                        m.getDataMovimentacao(),
                        m.getDescricao()))
                .toList();

        List<PrevisaoFinanceira> prevsEvento = previsoes.listarPorEvento(eventoId);
        long entradasPrevistas = prevsEvento.stream()
                .filter(p -> p.getSituacao() == SituacaoPrevisaoFinanceira.PENDENTE
                        && p.getTipo() == TipoMovimentacao.ENTRADA)
                .mapToLong(p -> ValoresBrl.paraCentavos(p.getValorEstimado()))
                .sum();
        long saidasPrevistas = prevsEvento.stream()
                .filter(p -> p.getSituacao() == SituacaoPrevisaoFinanceira.PENDENTE
                        && p.getTipo() == TipoMovimentacao.SAIDA)
                .mapToLong(p -> ValoresBrl.paraCentavos(p.getValorEstimado()))
                .sum();
        List<PrevisaoEventoResumo> prevsDto = prevsEvento.stream()
                .filter(p -> incluirCancelados || p.getSituacao() != SituacaoPrevisaoFinanceira.CANCELADA)
                .map(p -> new PrevisaoEventoResumo(
                        p.getId(),
                        p.getTipo(),
                        p.getSituacao(),
                        p.getCompraId(),
                        ValoresBrl.paraCentavos(p.getValorEstimado()),
                        p.getDataPrevista(),
                        p.getDescricao()))
                .toList();

        boolean possuiRegistros = !solicitacoesDto.isEmpty() || !comprasDto.isEmpty()
                || !movsDto.isEmpty() || !prevsDto.isEmpty();

        return new RegistrosFinanceirosEventoResposta(
                EventoResumo.de(evento),
                possuiRegistros,
                new TotaisEventoFinanceiroResposta(entradasAtivas, saidasAtivas, entradasPrevistas, saidasPrevistas),
                solicitacoesDto,
                comprasDto,
                movsDto,
                prevsDto);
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
