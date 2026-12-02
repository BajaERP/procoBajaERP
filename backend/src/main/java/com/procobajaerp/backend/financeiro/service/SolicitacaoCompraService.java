package com.procobajaerp.backend.financeiro.service;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.procobajaerp.backend.atividades.domain.PoliticaAtividades;
import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.equipe.domain.Subsistema;
import com.procobajaerp.backend.equipe.domain.Usuario;
import com.procobajaerp.backend.equipe.domain.Visibilidade;
import com.procobajaerp.backend.equipe.dto.Resumo;
import com.procobajaerp.backend.equipe.service.CatalogoEquipeService;
import com.procobajaerp.backend.financeiro.domain.AprovacaoCompra;
import com.procobajaerp.backend.financeiro.domain.Compra;
import com.procobajaerp.backend.financeiro.domain.DecisaoAprovacao;
import com.procobajaerp.backend.financeiro.domain.EscopoCompra;
import com.procobajaerp.backend.financeiro.domain.EventoFinanceiroRef;
import com.procobajaerp.backend.financeiro.domain.Fornecedor;
import com.procobajaerp.backend.financeiro.domain.HistoricoSolicitacaoCompra;
import com.procobajaerp.backend.financeiro.domain.MovimentacaoFinanceira;
import com.procobajaerp.backend.financeiro.domain.OrcamentoCompra;
import com.procobajaerp.backend.financeiro.domain.OrcamentoItem;
import com.procobajaerp.backend.financeiro.domain.PapelAprovador;
import com.procobajaerp.backend.financeiro.domain.PoliticaFinanceira;
import com.procobajaerp.backend.financeiro.domain.RevisaoSolicitacaoCompra;
import com.procobajaerp.backend.financeiro.domain.RevisaoSubsistema;
import com.procobajaerp.backend.financeiro.domain.SituacaoPrevisaoFinanceira;
import com.procobajaerp.backend.financeiro.domain.SolicitacaoCompra;
import com.procobajaerp.backend.financeiro.domain.SolicitacaoItem;
import com.procobajaerp.backend.financeiro.domain.StatusCompra;
import com.procobajaerp.backend.financeiro.domain.TipoMovimentacao;
import com.procobajaerp.backend.financeiro.domain.ValoresBrl;
import com.procobajaerp.backend.financeiro.dto.CancelarSolicitacaoRequisicao;
import com.procobajaerp.backend.financeiro.dto.CapacidadesModuloFinanceiroResposta;
import com.procobajaerp.backend.financeiro.dto.CapacidadesSolicitacaoResposta;
import com.procobajaerp.backend.financeiro.dto.CategoriaFinanceiraResumo;
import com.procobajaerp.backend.financeiro.dto.CompraResumoSolicitacaoResposta;
import com.procobajaerp.backend.financeiro.dto.CriarSolicitacaoRequisicao;
import com.procobajaerp.backend.financeiro.dto.DecisaoAprovacaoResposta;
import com.procobajaerp.backend.financeiro.dto.EditarSolicitacaoRequisicao;
import com.procobajaerp.backend.financeiro.dto.EventoResumo;
import com.procobajaerp.backend.financeiro.dto.FornecedorResumo;
import com.procobajaerp.backend.financeiro.dto.HistoricoSolicitacaoResposta;
import com.procobajaerp.backend.financeiro.dto.HistoricoSolicitacaoResposta.ItemHistoricoRevisao;
import com.procobajaerp.backend.financeiro.dto.HistoricoSolicitacaoResposta.ItemHistoricoStatus;
import com.procobajaerp.backend.financeiro.dto.ItemSolicitacaoRequisicao;
import com.procobajaerp.backend.financeiro.dto.ItemSolicitacaoResposta;
import com.procobajaerp.backend.financeiro.dto.MotivoOpcionalRequisicao;
import com.procobajaerp.backend.financeiro.dto.MovimentacaoResposta;
import com.procobajaerp.backend.financeiro.dto.OpcoesFinanceiroResposta;
import com.procobajaerp.backend.financeiro.dto.OrcamentoResposta;
import com.procobajaerp.backend.financeiro.dto.PrevisaoVinculadaResumo;
import com.procobajaerp.backend.financeiro.dto.RegistrarDecisaoRequisicao;
import com.procobajaerp.backend.financeiro.dto.RequisitosEnvioResposta;
import com.procobajaerp.backend.financeiro.dto.ResumoAprovacaoResposta;
import com.procobajaerp.backend.financeiro.dto.SalvarOrcamentoRequisicao;
import com.procobajaerp.backend.financeiro.dto.SolicitacaoDetalheResposta;
import com.procobajaerp.backend.financeiro.dto.SolicitacaoResumoResposta;
import com.procobajaerp.backend.financeiro.dto.SubsistemaFinanceiroResumo;
import com.procobajaerp.backend.financeiro.repository.AprovacaoCompraRepository;
import com.procobajaerp.backend.financeiro.repository.CategoriaFinanceiraRepository;
import com.procobajaerp.backend.financeiro.repository.CompraRepository;
import com.procobajaerp.backend.financeiro.repository.EventoFinanceiroRepository;
import com.procobajaerp.backend.financeiro.repository.FornecedorRepository;
import com.procobajaerp.backend.financeiro.repository.HistoricoSolicitacaoCompraRepository;
import com.procobajaerp.backend.financeiro.repository.MovimentacaoFinanceiraRepository;
import com.procobajaerp.backend.financeiro.repository.OrcamentoCompraRepository;
import com.procobajaerp.backend.financeiro.repository.OrcamentoItemRepository;
import com.procobajaerp.backend.financeiro.repository.PrevisaoFinanceiraRepository;
import com.procobajaerp.backend.financeiro.repository.RevisaoSolicitacaoCompraRepository;
import com.procobajaerp.backend.financeiro.repository.RevisaoSubsistemaRepository;
import com.procobajaerp.backend.financeiro.repository.SolicitacaoCompraRepository;
import com.procobajaerp.backend.financeiro.repository.SolicitacaoItemRepository;
import com.procobajaerp.backend.shared.AcessoNegadoException;
import com.procobajaerp.backend.shared.ConflitoException;
import com.procobajaerp.backend.shared.NaoEncontradoException;
import com.procobajaerp.backend.shared.RegraDeNegocioException;

/** Gestão de Solicitações de compra, Revisões imutáveis, Orçamentos, históricos e confidencialidade (#71). */
@Service
@Transactional
public class SolicitacaoCompraService {

    private static final int MINIMO_FORNECEDORES = 3;

    private static final Comparator<Subsistema> POR_NOME_SUBSISTEMA = Comparator
            .comparing(Subsistema::getNome, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(Subsistema::getId);

    private static final Comparator<SolicitacaoCompra> ORDEM_SOLICITACOES = Comparator
            .comparingInt((SolicitacaoCompra s) -> s.getStatus().ordemOperacional())
            .thenComparing((SolicitacaoCompra s) -> s.getAtualizadaEm() != null ? s.getAtualizadaEm() : s.getCriadaEm(),
                    Comparator.reverseOrder())
            .thenComparing(SolicitacaoCompra::getId, Comparator.reverseOrder());

    private final SolicitacaoCompraRepository solicitacoes;
    private final RevisaoSolicitacaoCompraRepository revisoes;
    private final RevisaoSubsistemaRepository revisoesSubsistemas;
    private final SolicitacaoItemRepository itens;
    private final OrcamentoCompraRepository orcamentos;
    private final OrcamentoItemRepository orcamentoItens;
    private final AprovacaoCompraRepository aprovacoes;
    private final HistoricoSolicitacaoCompraRepository historicos;
    private final CompraRepository compras;
    private final MovimentacaoFinanceiraRepository movimentacoes;
    private final PrevisaoFinanceiraRepository previsoes;
    private final FornecedorRepository fornecedores;
    private final CategoriaFinanceiraRepository categorias;
    private final EventoFinanceiroRepository eventos;
    private final CatalogoEquipeService equipe;

    public SolicitacaoCompraService(SolicitacaoCompraRepository solicitacoes,
            RevisaoSolicitacaoCompraRepository revisoes,
            RevisaoSubsistemaRepository revisoesSubsistemas,
            SolicitacaoItemRepository itens,
            OrcamentoCompraRepository orcamentos,
            OrcamentoItemRepository orcamentoItens,
            AprovacaoCompraRepository aprovacoes,
            HistoricoSolicitacaoCompraRepository historicos,
            CompraRepository compras,
            MovimentacaoFinanceiraRepository movimentacoes,
            PrevisaoFinanceiraRepository previsoes,
            FornecedorRepository fornecedores,
            CategoriaFinanceiraRepository categorias,
            EventoFinanceiroRepository eventos,
            CatalogoEquipeService equipe) {
        this.solicitacoes = solicitacoes;
        this.revisoes = revisoes;
        this.revisoesSubsistemas = revisoesSubsistemas;
        this.itens = itens;
        this.orcamentos = orcamentos;
        this.orcamentoItens = orcamentoItens;
        this.aprovacoes = aprovacoes;
        this.historicos = historicos;
        this.compras = compras;
        this.movimentacoes = movimentacoes;
        this.previsoes = previsoes;
        this.fornecedores = fornecedores;
        this.categorias = categorias;
        this.eventos = eventos;
        this.equipe = equipe;
    }

    @Transactional(readOnly = true)
    public OpcoesFinanceiroResposta opcoes(Long atorId) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        List<Subsistema> todosSubsistemas = equipe.listarSubsistemas().stream()
                .sorted(POR_NOME_SUBSISTEMA)
                .toList();
        List<SubsistemaFinanceiroResumo> subsistemasCriacao = subsistemasParaCriacao(ator, todosSubsistemas).stream()
                .map(SubsistemaFinanceiroResumo::de)
                .toList();
        List<SubsistemaFinanceiroResumo> subsistemasFiltro = todosSubsistemas.stream()
                .filter(s -> PoliticaAtividades.podeVerSubsistemaNoFiltro(ator, s))
                .map(SubsistemaFinanceiroResumo::de)
                .toList();

        boolean financeiro = PoliticaFinanceira.isFinanceiro(ator);
        List<CategoriaFinanceiraResumo> categoriasEntrada = List.of();
        List<CategoriaFinanceiraResumo> categoriasSaida = List.of();
        if (financeiro) {
            var todasCategorias = categorias.findByAtivoTrueOrderByNomeAscIdAsc();
            categoriasEntrada = todasCategorias.stream()
                    .filter(c -> c.getTipo() == TipoMovimentacao.ENTRADA)
                    .map(CategoriaFinanceiraResumo::de)
                    .toList();
            categoriasSaida = todasCategorias.stream()
                    .filter(c -> c.getTipo() == TipoMovimentacao.SAIDA)
                    .map(CategoriaFinanceiraResumo::de)
                    .toList();
        }

        List<FornecedorResumo> fornecedoresAtivos = PoliticaFinanceira.podeVerFornecedores(ator)
                ? fornecedores.findByAtivoTrueOrderByNomeAscIdAsc().stream().map(FornecedorResumo::de).toList()
                : List.of();

        Optional<Usuario> gestorFinanceiro = equipe.listarUsuariosCompletos().stream()
                .filter(Usuario::isGestorFinanceiro)
                .findFirst();
        Resumo gestorFinanceiroAtual = gestorFinanceiro
                .filter(u -> Visibilidade.podeVer(ator, u))
                .map(Resumo::de)
                .orElse(null);
        boolean exporAusencia = financeiro || ator.getPerfil() == Perfil.GESTOR
                || PoliticaFinanceira.podeSolicitarCompra(ator);
        boolean gestorFinanceiroAusente = exporAusencia && gestorFinanceiro.isEmpty();

        return new OpcoesFinanceiroResposta(
                new CapacidadesModuloFinanceiroResposta(
                        PoliticaFinanceira.podeSolicitarCompra(ator),
                        PoliticaFinanceira.podeSolicitarEscopoGeralECompartilhado(ator),
                        ator.isAtivo() && ator.getPerfil() == Perfil.CAPITAO_ADMIN,
                        ator.isGestorFinanceiro(),
                        financeiro,
                        financeiro,
                        financeiro),
                subsistemasCriacao,
                subsistemasFiltro,
                categoriasEntrada,
                categoriasSaida,
                fornecedoresAtivos,
                gestorFinanceiroAtual,
                gestorFinanceiroAusente);
    }

    @Transactional(readOnly = true)
    public List<SolicitacaoResumoResposta> listar(Long atorId, StatusCompra status, EscopoCompra escopo,
            Long subsistemaId, Long solicitanteId, Boolean apenasMinhas, Long eventoId, String busca) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        List<SolicitacaoCompra> todas = solicitacoes.listarCompletas();
        if (todas.isEmpty()) {
            return List.of();
        }

        List<Long> ids = todas.stream().map(SolicitacaoCompra::getId).toList();
        Map<String, RevisaoSolicitacaoCompra> revisoesPorChave = revisoes.listarPorSolicitacoes(ids).stream()
                .collect(Collectors.toMap(r -> chave(r.getSolicitacaoId(), r.getNumeroRevisao()), Function.identity()));
        Map<String, List<Subsistema>> subsistemasPorChave = revisoesSubsistemas.listarPorSolicitacoes(ids).stream()
                .collect(Collectors.groupingBy(
                        rs -> chave(rs.getSolicitacaoId(), rs.getRevisaoSolicitacao()),
                        Collectors.mapping(RevisaoSubsistema::getSubsistema, Collectors.toList())));
        Map<String, List<SolicitacaoItem>> itensPorChave = itens.findBySolicitacaoIdInOrderByIdAsc(ids).stream()
                .collect(Collectors.groupingBy(i -> chave(i.getSolicitacaoId(), i.getRevisaoSolicitacao())));
        Map<String, List<OrcamentoCompra>> orcamentosPorChave = orcamentos.listarPorSolicitacoes(ids).stream()
                .collect(Collectors.groupingBy(o -> chave(o.getSolicitacaoId(), o.getRevisaoSolicitacao())));

        String termo = busca == null || busca.isBlank() ? null : busca.strip().toLowerCase(Locale.ROOT);

        return todas.stream()
                .filter(s -> PoliticaFinanceira.podeVerSolicitacao(
                        ator, s, subsistemasPorChave.getOrDefault(chave(s.getId(), s.getRevisaoAtual()), List.of())))
                .filter(s -> status == null || s.getStatus() == status)
                .filter(s -> escopo == null || s.getEscopo() == escopo)
                .filter(s -> subsistemaId == null || subsistemasPorChave
                        .getOrDefault(chave(s.getId(), s.getRevisaoAtual()), List.of()).stream()
                        .anyMatch(sub -> sub.getId().equals(subsistemaId)))
                .filter(s -> solicitanteId == null || s.getSolicitante().getId().equals(solicitanteId))
                .filter(s -> !Boolean.TRUE.equals(apenasMinhas) || s.getSolicitante().getId().equals(ator.getId()))
                .filter(s -> {
                    if (eventoId == null) {
                        return true;
                    }
                    RevisaoSolicitacaoCompra rev = revisoesPorChave.get(chave(s.getId(), s.getRevisaoAtual()));
                    return rev != null && rev.getEvento() != null && rev.getEvento().getId().equals(eventoId);
                })
                .filter(s -> termo == null || contemTermo(s, termo))
                .sorted(ORDEM_SOLICITACOES)
                .map(s -> {
                    String ch = chave(s.getId(), s.getRevisaoAtual());
                    return resumo(
                            ator,
                            s,
                            revisoesPorChave.get(ch),
                            subsistemasPorChave.getOrDefault(ch, List.of()),
                            itensPorChave.getOrDefault(ch, List.of()),
                            orcamentosPorChave.getOrDefault(ch, List.of()));
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public SolicitacaoDetalheResposta buscar(Long atorId, Long id) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        SolicitacaoCompra solicitacao = buscarVisivel(ator, id);
        return montarDetalhe(ator, solicitacao);
    }

    @Transactional(readOnly = true)
    public HistoricoSolicitacaoResposta historico(Long atorId, Long id) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        SolicitacaoCompra solicitacao = buscarVisivel(ator, id);
        boolean autorizado = PoliticaFinanceira.valoresAutorizados(ator, solicitacao);

        List<ItemHistoricoStatus> historicoStatus = historicos.listarPorSolicitacao(id).stream()
                .map(h -> new ItemHistoricoStatus(
                        h.getId(),
                        h.getStatusAnterior(),
                        h.getStatusNovo(),
                        autorizado ? h.getMotivo() : null,
                        Resumo.de(h.getAlteradoPor()),
                        h.getAlteradoEm()))
                .toList();

        List<RevisaoSolicitacaoCompra> todasRevisoes = revisoes.listarPorSolicitacao(id);
        Map<Integer, List<Subsistema>> subsPorRevisao = revisoesSubsistemas.listarPorSolicitacao(id).stream()
                .collect(Collectors.groupingBy(
                        RevisaoSubsistema::getRevisaoSolicitacao,
                        Collectors.mapping(RevisaoSubsistema::getSubsistema, Collectors.toList())));
        Map<Integer, List<SolicitacaoItem>> itensPorRevisao = itens
                .findBySolicitacaoIdOrderByRevisaoSolicitacaoAscIdAsc(id).stream()
                .collect(Collectors.groupingBy(SolicitacaoItem::getRevisaoSolicitacao));
        Map<Integer, List<OrcamentoCompra>> orcamentosPorRevisao = orcamentos.listarPorSolicitacao(id).stream()
                .collect(Collectors.groupingBy(OrcamentoCompra::getRevisaoSolicitacao));
        Map<Integer, List<AprovacaoCompra>> aprovacoesPorRevisao = aprovacoes.listarPorSolicitacao(id).stream()
                .collect(Collectors.groupingBy(AprovacaoCompra::getRevisaoSolicitacao));

        Map<Long, Set<Long>> itensCobertosPorOrcamento = mapearItensCobertos(
                orcamentosPorRevisao.values().stream().flatMap(List::stream).map(OrcamentoCompra::getId).toList());
        Usuario capitaoVigente = buscarCapitaoVigente();
        Usuario financeiroVigente = buscarGestorFinanceiroVigente();

        List<ItemHistoricoRevisao> listaRevisoes = new ArrayList<>();
        for (RevisaoSolicitacaoCompra rev : todasRevisoes) {
            int num = rev.getNumeroRevisao();
            List<SubsistemaFinanceiroResumo> subsResumo = subsPorRevisao.getOrDefault(num, List.of()).stream()
                    .map(SubsistemaFinanceiroResumo::de)
                    .toList();
            List<SolicitacaoItem> itensRev = itensPorRevisao.getOrDefault(num, List.of());
            List<ItemSolicitacaoResposta> itensResposta = mapearItens(itensRev, autorizado);
            List<OrcamentoResposta> orcamentosResposta = autorizado
                    ? mapearOrcamentos(orcamentosPorRevisao.getOrDefault(num, List.of()), itensRev,
                            itensCobertosPorOrcamento)
                    : List.of();
            List<DecisaoAprovacaoResposta> decisoesResposta = autorizado
                    ? montarResumoAprovacao(
                            aprovacoesPorRevisao.getOrDefault(num, List.of()),
                            num == solicitacao.getRevisaoAtual()
                                    && solicitacao.getStatus() == StatusCompra.AGUARDANDO_APROVACAO,
                            capitaoVigente,
                            financeiroVigente).decisoes()
                    : List.of();
            listaRevisoes.add(new ItemHistoricoRevisao(
                    num,
                    rev.getTituloSnapshot(),
                    rev.getDescricaoSnapshot(),
                    rev.getEscopoSnapshot(),
                    rev.getEscopoSnapshot() == EscopoCompra.SUBSISTEMAS && subsResumo.size() > 1,
                    subsResumo,
                    EventoResumo.de(rev.getEvento()),
                    rev.getCriadaEm(),
                    rev.getEnviadaEm(),
                    autorizado ? rev.getObservacoes() : null,
                    itensResposta,
                    orcamentosResposta,
                    decisoesResposta));
        }

        return new HistoricoSolicitacaoResposta(id, autorizado, historicoStatus, listaRevisoes);
    }

    public SolicitacaoDetalheResposta criar(Long atorId, CriarSolicitacaoRequisicao dados) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        if (!PoliticaFinanceira.podeSolicitarCompra(ator)) {
            throw new AcessoNegadoException("Seu Perfil não permite criar Solicitações de compra.");
        }

        List<Subsistema> subsistemasResolvidos = validarEResolverSubsistemas(ator, dados.escopo(),
                dados.subsistemaIds());
        EventoFinanceiroRef evento = resolverEvento(dados.eventoId());
        OffsetDateTime agora = OffsetDateTime.now();

        SolicitacaoCompra nova = solicitacoes.saveAndFlush(new SolicitacaoCompra(
                dados.titulo().strip(),
                normalizar(dados.descricao()),
                ator,
                dados.escopo(),
                agora));
        RevisaoSolicitacaoCompra rev1 = revisoes.saveAndFlush(new RevisaoSolicitacaoCompra(
                nova.getId(),
                1,
                nova.getTitulo(),
                nova.getDescricao(),
                nova.getEscopo(),
                evento,
                agora,
                normalizar(dados.observacoes())));

        salvarSubsistemasDaRevisao(nova.getId(), 1, subsistemasResolvidos);
        if (dados.itens() != null && !dados.itens().isEmpty()) {
            List<SolicitacaoItem> novosItens = new ArrayList<>();
            for (ItemSolicitacaoRequisicao item : dados.itens()) {
                novosItens.add(new SolicitacaoItem(
                        nova.getId(),
                        1,
                        item.descricao().strip(),
                        ValoresBrl.normalizarQuantidade(item.quantidade()),
                        normalizar(item.unidade()),
                        normalizar(item.linkReferencia()),
                        ValoresBrl.deCentavosOuNulo(item.valorUnitarioEstimadoCentavos()),
                        normalizar(item.observacoes())));
            }
            itens.saveAllAndFlush(novosItens);
        }

        historicos.saveAndFlush(new HistoricoSolicitacaoCompra(
                nova.getId(), 1, null, StatusCompra.PLANEJADA, null, ator, agora));
        return montarDetalhe(ator, nova, rev1);
    }

    public SolicitacaoDetalheResposta editar(Long atorId, Long id, EditarSolicitacaoRequisicao dados) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        SolicitacaoCompra solicitacao = travarVisivel(ator, id);
        exigirAutorEdicao(ator, solicitacao);

        RevisaoSolicitacaoCompra revAtual = buscarRevisaoAtual(solicitacao);
        if (solicitacao.getStatus() != StatusCompra.PLANEJADA || revAtual.isEnviada()) {
            throw new ConflitoException("Apenas Solicitações em planejamento e com Revisão aberta podem ser editadas.");
        }

        List<Subsistema> subsistemasResolvidos = validarEResolverSubsistemas(ator, dados.escopo(),
                dados.subsistemaIds());
        EventoFinanceiroRef evento = resolverEvento(dados.eventoId());
        OffsetDateTime agora = OffsetDateTime.now();

        solicitacao.atualizarPlanejamento(dados.titulo().strip(), normalizar(dados.descricao()), dados.escopo(), agora);
        revAtual.atualizarSnapshot(solicitacao.getTitulo(), solicitacao.getDescricao(), solicitacao.getEscopo(), evento,
                normalizar(dados.observacoes()));

        revisoesSubsistemas.removerDaRevisao(id, solicitacao.getRevisaoAtual());
        revisoesSubsistemas.flush();
        salvarSubsistemasDaRevisao(id, solicitacao.getRevisaoAtual(), subsistemasResolvidos);

        reconciliarItens(id, solicitacao.getRevisaoAtual(), dados.itens());
        return montarDetalhe(ator, solicitacao, revAtual);
    }

    public SolicitacaoDetalheResposta adicionarOrcamento(Long atorId, Long solicitacaoId,
            SalvarOrcamentoRequisicao dados) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        SolicitacaoCompra solicitacao = travarVisivel(ator, solicitacaoId);
        exigirAutorEdicao(ator, solicitacao);

        RevisaoSolicitacaoCompra revAtual = buscarRevisaoAtual(solicitacao);
        exigirRevisaoPlanejadaAberta(solicitacao, revAtual);

        Fornecedor fornecedor = exigirFornecedorAtivo(dados.fornecedorId());
        String moeda = ValoresBrl.validarMoedaBrl(dados.moeda());
        Map<Long, SolicitacaoItem> itensDaRevisao = mapearItensDaRevisao(solicitacaoId, solicitacao.getRevisaoAtual());
        List<Long> itemIds = validarItemIdsDaRevisao(dados.itemIds(), itensDaRevisao);

        OrcamentoCompra novo = orcamentos.saveAndFlush(new OrcamentoCompra(
                solicitacaoId,
                solicitacao.getRevisaoAtual(),
                fornecedor,
                dados.linkOrcamento().strip(),
                ValoresBrl.deCentavos(dados.valorTotalCentavos()),
                moeda,
                dados.dataCotacao(),
                normalizar(dados.observacoes())));
        salvarCoberturaItens(novo.getId(), solicitacaoId, solicitacao.getRevisaoAtual(), itemIds, itensDaRevisao);
        solicitacao.atualizarStatus(StatusCompra.PLANEJADA, OffsetDateTime.now());
        return montarDetalhe(ator, solicitacao, revAtual);
    }

    public SolicitacaoDetalheResposta editarOrcamento(Long atorId, Long solicitacaoId, Long orcamentoId,
            SalvarOrcamentoRequisicao dados) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        SolicitacaoCompra solicitacao = travarVisivel(ator, solicitacaoId);
        exigirAutorEdicao(ator, solicitacao);

        RevisaoSolicitacaoCompra revAtual = buscarRevisaoAtual(solicitacao);
        exigirRevisaoPlanejadaAberta(solicitacao, revAtual);

        OrcamentoCompra orcamento = orcamentos
                .buscarDaRevisao(orcamentoId, solicitacaoId, solicitacao.getRevisaoAtual())
                .orElseThrow(() -> new NaoEncontradoException("Orçamento não encontrado na Revisão atual."));

        Fornecedor fornecedor = exigirFornecedorAtivo(dados.fornecedorId());
        String moeda = ValoresBrl.validarMoedaBrl(dados.moeda());
        Map<Long, SolicitacaoItem> itensDaRevisao = mapearItensDaRevisao(solicitacaoId, solicitacao.getRevisaoAtual());
        List<Long> itemIds = validarItemIdsDaRevisao(dados.itemIds(), itensDaRevisao);

        orcamento.atualizar(
                fornecedor,
                dados.linkOrcamento().strip(),
                ValoresBrl.deCentavos(dados.valorTotalCentavos()),
                moeda,
                dados.dataCotacao(),
                normalizar(dados.observacoes()));
        orcamentoItens.removerPorOrcamento(orcamentoId);
        orcamentoItens.flush();
        salvarCoberturaItens(orcamentoId, solicitacaoId, solicitacao.getRevisaoAtual(), itemIds, itensDaRevisao);
        solicitacao.atualizarStatus(StatusCompra.PLANEJADA, OffsetDateTime.now());
        return montarDetalhe(ator, solicitacao, revAtual);
    }

    public SolicitacaoDetalheResposta removerOrcamento(Long atorId, Long solicitacaoId, Long orcamentoId) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        SolicitacaoCompra solicitacao = travarVisivel(ator, solicitacaoId);
        exigirAutorEdicao(ator, solicitacao);

        RevisaoSolicitacaoCompra revAtual = buscarRevisaoAtual(solicitacao);
        exigirRevisaoPlanejadaAberta(solicitacao, revAtual);

        OrcamentoCompra orcamento = orcamentos
                .buscarDaRevisao(orcamentoId, solicitacaoId, solicitacao.getRevisaoAtual())
                .orElseThrow(() -> new NaoEncontradoException("Orçamento não encontrado na Revisão atual."));

        orcamentoItens.removerPorOrcamento(orcamentoId);
        orcamentoItens.flush();
        orcamentos.delete(orcamento);
        orcamentos.flush();
        solicitacao.atualizarStatus(StatusCompra.PLANEJADA, OffsetDateTime.now());
        return montarDetalhe(ator, solicitacao, revAtual);
    }

    public SolicitacaoDetalheResposta enviar(Long atorId, Long id, MotivoOpcionalRequisicao dados) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        SolicitacaoCompra solicitacao = travarVisivel(ator, id);
        exigirAutorEdicao(ator, solicitacao);

        RevisaoSolicitacaoCompra revAtual = buscarRevisaoAtual(solicitacao);
        exigirRevisaoPlanejadaAberta(solicitacao, revAtual);

        List<SolicitacaoItem> itensRev = itens.findBySolicitacaoIdAndRevisaoSolicitacaoOrderByIdAsc(
                id, solicitacao.getRevisaoAtual());
        List<OrcamentoCompra> orcamentosRev = orcamentos.listarDaRevisao(id, solicitacao.getRevisaoAtual());
        Map<Long, Set<Long>> cobertura = mapearItensCobertos(
                orcamentosRev.stream().map(OrcamentoCompra::getId).toList());
        RequisitosEnvioResposta requisitos = avaliarRequisitosEnvio(itensRev, orcamentosRev, cobertura);

        if (!requisitos.prontaParaEnvio()) {
            String mensagem = itensRev.isEmpty()
                    ? "Inclua pelo menos um item antes de enviar a Solicitação para aprovação."
                    : "A Revisão precisa de ao menos 3 Orçamentos válidos de Fornecedores distintos cobrindo todos os itens e quantidades.";
            Map<String, String> erros = new LinkedHashMap<>();
            if (itensRev.isEmpty()) {
                erros.put("itens", "Inclua pelo menos um item na Revisão.");
            } else {
                erros.put("orcamentos", "Inclua pelo menos 3 Orçamentos válidos de Fornecedores distintos.");
            }
            throw new RegraDeNegocioException(mensagem, Map.of(
                    "codigo", "REVISAO_INCOMPLETA_PARA_ENVIO",
                    "fornecedoresValidos", requisitos.fornecedoresValidos(),
                    "minimoFornecedores", MINIMO_FORNECEDORES,
                    "itensSemCoberturaCompleta", requisitos.itensSemCoberturaCompleta(),
                    "erros", erros));
        }

        OffsetDateTime agora = OffsetDateTime.now();
        String obs = dados == null ? null : normalizar(dados.observacoes());
        revAtual.marcarEnviada(agora, obs);
        solicitacao.enviarParaAprovacao(agora);
        historicos.saveAndFlush(new HistoricoSolicitacaoCompra(
                id, solicitacao.getRevisaoAtual(), StatusCompra.PLANEJADA, StatusCompra.AGUARDANDO_APROVACAO,
                obs, ator, agora));
        return montarDetalhe(ator, solicitacao, revAtual);
    }

    public SolicitacaoDetalheResposta retirar(Long atorId, Long id, MotivoOpcionalRequisicao dados) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        SolicitacaoCompra solicitacao = travarVisivel(ator, id);
        if (!PoliticaFinanceira.isFinanceiro(ator) && !solicitacao.getSolicitante().getId().equals(ator.getId())) {
            throw new AcessoNegadoException("Seu Perfil não permite retirar esta Solicitação da análise.");
        }
        if (solicitacao.getStatus() != StatusCompra.AGUARDANDO_APROVACAO) {
            throw new ConflitoException("Apenas Solicitações aguardando aprovação podem ser retiradas da análise.");
        }

        String motivo = dados == null ? null : normalizar(dados.motivo());
        return clonarParaNovaRevisao(ator, solicitacao, StatusCompra.AGUARDANDO_APROVACAO, motivo);
    }

    public SolicitacaoDetalheResposta novaRevisao(Long atorId, Long id, MotivoOpcionalRequisicao dados) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        SolicitacaoCompra solicitacao = travarVisivel(ator, id);
        StatusCompra statusAnterior = solicitacao.getStatus();

        if (statusAnterior == StatusCompra.REPROVADA) {
            if (!PoliticaFinanceira.isFinanceiro(ator) && !solicitacao.getSolicitante().getId().equals(ator.getId())) {
                throw new AcessoNegadoException("Seu Perfil não permite preparar nova Revisão desta Solicitação.");
            }
        } else if (statusAnterior == StatusCompra.APROVADA) {
            if (!PoliticaFinanceira.isFinanceiro(ator)) {
                throw new AcessoNegadoException("Apenas Capitão ou Gestor Financeiro pode reabrir Compra aprovada.");
            }
            Compra compra = compras.findBySolicitacaoId(id).orElse(null);
            if (compra != null && compra.getRealizadaEm() != null) {
                throw new ConflitoException("Compras já pagas não podem ser reabertas por nova Revisão.");
            }
        } else {
            throw new ConflitoException(
                    "Nova Revisão só pode ser aberta a partir de Solicitação reprovada ou aprovada sem Pagamento.");
        }

        String motivo = dados == null ? null : normalizar(dados.motivo());
        if (statusAnterior == StatusCompra.APROVADA) {
            compras.findBySolicitacaoId(id).ifPresent(compra -> previsoes
                    .buscarPorCompraNaoCancelada(compra.getId(), SituacaoPrevisaoFinanceira.CANCELADA)
                    .ifPresent(prev -> {
                        if (prev.getSituacao() == SituacaoPrevisaoFinanceira.PENDENTE) {
                            String motivoPrev = motivo != null ? motivo
                                    : "Cancelada automaticamente na reabertura para a Revisão #"
                                            + (solicitacao.getRevisaoAtual() + 1);
                            prev.cancelar(ator, OffsetDateTime.now(), motivoPrev);
                            previsoes.flush();
                        }
                    }));
        }
        return clonarParaNovaRevisao(ator, solicitacao, statusAnterior, motivo);
    }

    public SolicitacaoDetalheResposta cancelar(Long atorId, Long id, CancelarSolicitacaoRequisicao dados) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        SolicitacaoCompra solicitacao = travarVisivel(ator, id);
        StatusCompra statusAnterior = solicitacao.getStatus();

        if (!PoliticaFinanceira.isFinanceiro(ator) && !solicitacao.getSolicitante().getId().equals(ator.getId())) {
            throw new AcessoNegadoException("Seu Perfil não permite cancelar esta Solicitação.");
        }
        if (statusAnterior != StatusCompra.PLANEJADA
                && statusAnterior != StatusCompra.AGUARDANDO_APROVACAO
                && statusAnterior != StatusCompra.REPROVADA) {
            throw new ConflitoException(
                    "Cancelamento da Solicitação só é permitido em Planejada, Aguardando aprovação ou Reprovada.");
        }

        OffsetDateTime agora = OffsetDateTime.now();
        String motivo = dados.motivo().strip();
        solicitacao.cancelar(agora);
        historicos.saveAndFlush(new HistoricoSolicitacaoCompra(
                id, solicitacao.getRevisaoAtual(), statusAnterior, StatusCompra.CANCELADA, motivo, ator, agora));
        return montarDetalhe(ator, solicitacao);
    }

    public SolicitacaoDetalheResposta decidir(Long atorId, Long id, RegistrarDecisaoRequisicao dados) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        PapelAprovador papel = PoliticaFinanceira.papelAprovadorDe(ator);
        if (papel == null) {
            throw new AcessoNegadoException(
                    "Apenas Capitão ativo ou Gestor Financeiro pode aprovar ou reprovar Revisões.");
        }

        SolicitacaoCompra solicitacao = travarVisivel(ator, id);
        int revisaoNum = solicitacao.getRevisaoAtual();
        RevisaoSolicitacaoCompra revAtual = buscarRevisaoAtual(solicitacao);
        if (solicitacao.getStatus() != StatusCompra.AGUARDANDO_APROVACAO || !revAtual.isEnviada()) {
            throw new ConflitoException("A Solicitação não está aguardando aprovação na Revisão atual.");
        }

        String justificativa = normalizar(dados.justificativa());
        if (dados.decisao() == DecisaoAprovacao.APROVADA) {
            if (dados.orcamentoId() == null) {
                throw new RegraDeNegocioException(
                        "Informe o Orçamento aprovado para registrar a aprovação.",
                        Map.of("codigo", "ORCAMENTO_OBRIGATORIO", "erros",
                                Map.of("orcamentoId", "Selecione um Orçamento da Revisão atual.")));
            }
            if (orcamentos.buscarDaRevisao(dados.orcamentoId(), id, revisaoNum).isEmpty()) {
                throw new RegraDeNegocioException(
                        "O Orçamento informado não pertence à Revisão atual da Solicitação.",
                        Map.of("codigo", "ORCAMENTO_FORA_DA_REVISAO", "erros",
                                Map.of("orcamentoId", "Escolha um Orçamento desta Revisão.")));
            }
        } else {
            if (justificativa == null) {
                throw new RegraDeNegocioException(
                        "Informe uma justificativa para reprovar a Revisão.",
                        Map.of("codigo", "JUSTIFICATIVA_OBRIGATORIA", "erros",
                                Map.of("justificativa", "A justificativa é obrigatória ao reprovar.")));
            }
            if (dados.orcamentoId() != null) {
                throw new RegraDeNegocioException(
                        "Reprovação não deve apontar para um Orçamento.",
                        Map.of("codigo", "ORCAMENTO_NAO_APLICAVEL_EM_REPROVACAO", "erros",
                                Map.of("orcamentoId", "Deixe orcamentoId nulo ao reprovar.")));
            }
        }

        List<AprovacaoCompra> listaRev = aprovacoes.listarDaRevisao(id, revisaoNum);
        AprovacaoCompra ultimaDoAtor = null;
        for (AprovacaoCompra ap : listaRev) {
            if (ap.getPapelAprovador() == papel && ap.getAprovador().getId().equals(ator.getId())) {
                ultimaDoAtor = ap;
            }
        }
        if (ultimaDoAtor != null
                && ultimaDoAtor.getDecisao() == dados.decisao()
                && Objects.equals(ultimaDoAtor.getOrcamentoId(), dados.orcamentoId())) {
            throw new ConflitoException(
                    "Você já registrou exatamente esta decisão na Revisão atual.",
                    Map.of("codigo", "DECISAO_DUPLICADA"));
        }

        OffsetDateTime agora = OffsetDateTime.now();
        aprovacoes.saveAndFlush(new AprovacaoCompra(
                id, revisaoNum, papel, ator, dados.decisao(), dados.orcamentoId(), justificativa, agora));

        if (dados.decisao() == DecisaoAprovacao.REPROVADA) {
            solicitacao.atualizarStatus(StatusCompra.REPROVADA, agora);
            historicos.saveAndFlush(new HistoricoSolicitacaoCompra(
                    id, revisaoNum, StatusCompra.AGUARDANDO_APROVACAO, StatusCompra.REPROVADA,
                    justificativa, ator, agora));
            return montarDetalhe(ator, solicitacao, revAtual);
        }

        PapelAprovador outroPapel = papel == PapelAprovador.CAPITAO
                ? PapelAprovador.GESTOR_FINANCEIRO
                : PapelAprovador.CAPITAO;
        Usuario outroTitular = outroPapel == PapelAprovador.CAPITAO
                ? buscarCapitaoVigente()
                : buscarGestorFinanceiroVigente();
        AprovacaoCompra ultimaDoOutro = null;
        if (outroTitular != null) {
            for (AprovacaoCompra ap : listaRev) {
                if (ap.getPapelAprovador() == outroPapel
                        && ap.getAprovador().getId().equals(outroTitular.getId())) {
                    ultimaDoOutro = ap;
                }
            }
        }

        if (ultimaDoOutro != null
                && ultimaDoOutro.getDecisao() == DecisaoAprovacao.APROVADA
                && Objects.equals(ultimaDoOutro.getOrcamentoId(), dados.orcamentoId())) {
            solicitacao.atualizarStatus(StatusCompra.APROVADA, agora);
            historicos.saveAndFlush(new HistoricoSolicitacaoCompra(
                    id, revisaoNum, StatusCompra.AGUARDANDO_APROVACAO, StatusCompra.APROVADA,
                    justificativa, ator, agora));
            Compra existente = compras.findBySolicitacaoId(id).orElse(null);
            if (existente == null) {
                compras.saveAndFlush(new Compra(id, revisaoNum, dados.orcamentoId()));
            } else {
                existente.atualizarAprovacao(revisaoNum, dados.orcamentoId());
                compras.flush();
            }
        } else {
            solicitacao.atualizarStatus(StatusCompra.AGUARDANDO_APROVACAO, agora);
        }
        return montarDetalhe(ator, solicitacao, revAtual);
    }

    private SolicitacaoDetalheResposta clonarParaNovaRevisao(Usuario ator, SolicitacaoCompra solicitacao,
            StatusCompra statusAnterior, String motivo) {
        int revisaoAnteriorNum = solicitacao.getRevisaoAtual();
        int novaRevisaoNum = revisaoAnteriorNum + 1;
        RevisaoSolicitacaoCompra revisaoAnterior = buscarRevisaoAtual(solicitacao);
        List<Subsistema> subsistemasAnteriores = revisoesSubsistemas.listarPorSolicitacao(solicitacao.getId()).stream()
                .filter(rs -> rs.getRevisaoSolicitacao() == revisaoAnteriorNum)
                .map(RevisaoSubsistema::getSubsistema)
                .toList();
        List<SolicitacaoItem> itensAnteriores = itens.findBySolicitacaoIdAndRevisaoSolicitacaoOrderByIdAsc(
                solicitacao.getId(), revisaoAnteriorNum);
        List<OrcamentoCompra> orcamentosAnteriores = orcamentos.listarDaRevisao(solicitacao.getId(), revisaoAnteriorNum);
        Map<Long, Set<Long>> coberturaAnterior = mapearItensCobertos(
                orcamentosAnteriores.stream().map(OrcamentoCompra::getId).toList());

        OffsetDateTime agora = OffsetDateTime.now();
        RevisaoSolicitacaoCompra novaRevisao = revisoes.saveAndFlush(new RevisaoSolicitacaoCompra(
                solicitacao.getId(),
                novaRevisaoNum,
                revisaoAnterior.getTituloSnapshot(),
                revisaoAnterior.getDescricaoSnapshot(),
                revisaoAnterior.getEscopoSnapshot(),
                revisaoAnterior.getEvento(),
                agora,
                revisaoAnterior.getObservacoes()));
        salvarSubsistemasDaRevisao(solicitacao.getId(), novaRevisaoNum, subsistemasAnteriores);

        Map<Long, SolicitacaoItem> mapaNovoItemPorAntigo = new LinkedHashMap<>();
        if (!itensAnteriores.isEmpty()) {
            for (SolicitacaoItem antigo : itensAnteriores) {
                SolicitacaoItem clonado = itens.save(new SolicitacaoItem(
                        solicitacao.getId(),
                        novaRevisaoNum,
                        antigo.getDescricao(),
                        antigo.getQuantidade(),
                        antigo.getUnidade(),
                        antigo.getLinkReferencia(),
                        antigo.getValorUnitarioEstimado(),
                        antigo.getObservacoes()));
                mapaNovoItemPorAntigo.put(antigo.getId(), clonado);
            }
            itens.flush();
        }

        if (!orcamentosAnteriores.isEmpty()) {
            List<OrcamentoItem> novasCoberturas = new ArrayList<>();
            for (OrcamentoCompra antigo : orcamentosAnteriores) {
                OrcamentoCompra clonado = orcamentos.saveAndFlush(new OrcamentoCompra(
                        solicitacao.getId(),
                        novaRevisaoNum,
                        antigo.getFornecedor(),
                        antigo.getLinkOrcamento(),
                        antigo.getValorTotal(),
                        antigo.getMoeda(),
                        antigo.getDataCotacao(),
                        antigo.getObservacoes()));
                for (Long itemAntigoId : coberturaAnterior.getOrDefault(antigo.getId(), Set.of())) {
                    SolicitacaoItem novoItem = mapaNovoItemPorAntigo.get(itemAntigoId);
                    if (novoItem != null) {
                        novasCoberturas.add(new OrcamentoItem(
                                clonado.getId(), novoItem.getId(), solicitacao.getId(), novaRevisaoNum,
                                novoItem.getQuantidade()));
                    }
                }
            }
            if (!novasCoberturas.isEmpty()) {
                orcamentoItens.saveAllAndFlush(novasCoberturas);
            }
        }

        solicitacao.abrirNovaRevisaoPlanejada(novaRevisaoNum, agora);
        historicos.saveAndFlush(new HistoricoSolicitacaoCompra(
                solicitacao.getId(), novaRevisaoNum, statusAnterior, StatusCompra.PLANEJADA, motivo, ator, agora));
        return montarDetalhe(ator, solicitacao, novaRevisao);
    }

    private void reconciliarItens(Long solicitacaoId, int numeroRevisao, List<ItemSolicitacaoRequisicao> entrada) {
        List<ItemSolicitacaoRequisicao> desejados = entrada == null ? List.of() : entrada;
        List<SolicitacaoItem> existentes = itens.findBySolicitacaoIdAndRevisaoSolicitacaoOrderByIdAsc(
                solicitacaoId, numeroRevisao);
        Map<Long, SolicitacaoItem> existentesPorId = existentes.stream()
                .collect(Collectors.toMap(SolicitacaoItem::getId, Function.identity()));

        Set<Long> idsMantidos = new HashSet<>();
        List<Long> itensParaLimparOrcamentos = new ArrayList<>();
        for (ItemSolicitacaoRequisicao req : desejados) {
            if (req.id() != null) {
                SolicitacaoItem existente = existentesPorId.get(req.id());
                if (existente == null) {
                    throw new RegraDeNegocioException(
                            "Item de Solicitação inválido para a Revisão atual.",
                            Map.of("erros", Map.of("itens", "Item #" + req.id() + " não pertence à Revisão atual.")));
                }
                if (!idsMantidos.add(req.id())) {
                    throw new RegraDeNegocioException(
                            "Não repita o mesmo identificador de item na edição.",
                            Map.of("erros", Map.of("itens", "Identificador de item duplicado: " + req.id())));
                }
                BigDecimal novaQtd = ValoresBrl.normalizarQuantidade(req.quantidade());
                if (existente.getQuantidade().compareTo(novaQtd) != 0) {
                    itensParaLimparOrcamentos.add(req.id());
                }
            } else {
                ValoresBrl.normalizarQuantidade(req.quantidade());
            }
        }

        List<SolicitacaoItem> removidos = existentes.stream()
                .filter(e -> !idsMantidos.contains(e.getId()))
                .toList();
        for (SolicitacaoItem removido : removidos) {
            itensParaLimparOrcamentos.add(removido.getId());
        }

        if (!itensParaLimparOrcamentos.isEmpty()) {
            orcamentoItens.removerPorItens(itensParaLimparOrcamentos);
            orcamentoItens.flush();
        }
        if (!removidos.isEmpty()) {
            itens.deleteAll(removidos);
            itens.flush();
        }

        for (ItemSolicitacaoRequisicao req : desejados) {
            BigDecimal quantidadeNormalizada = ValoresBrl.normalizarQuantidade(req.quantidade());
            if (req.id() != null) {
                SolicitacaoItem existente = existentesPorId.get(req.id());
                existente.atualizar(
                        req.descricao().strip(),
                        quantidadeNormalizada,
                        normalizar(req.unidade()),
                        normalizar(req.linkReferencia()),
                        ValoresBrl.deCentavosOuNulo(req.valorUnitarioEstimadoCentavos()),
                        normalizar(req.observacoes()));
            } else {
                itens.save(new SolicitacaoItem(
                        solicitacaoId,
                        numeroRevisao,
                        req.descricao().strip(),
                        quantidadeNormalizada,
                        normalizar(req.unidade()),
                        normalizar(req.linkReferencia()),
                        ValoresBrl.deCentavosOuNulo(req.valorUnitarioEstimadoCentavos()),
                        normalizar(req.observacoes())));
            }
        }
        itens.flush();
    }

    private SolicitacaoResumoResposta resumo(Usuario ator, SolicitacaoCompra s, RevisaoSolicitacaoCompra rev,
            List<Subsistema> subsistemas, List<SolicitacaoItem> itensRev, List<OrcamentoCompra> orcamentosRev) {
        boolean autorizado = PoliticaFinanceira.valoresAutorizados(ator, s);
        Long valorReferencia = null;
        if (autorizado) {
            if (!orcamentosRev.isEmpty()) {
                valorReferencia = orcamentosRev.stream()
                        .map(o -> ValoresBrl.paraCentavos(o.getValorTotal()))
                        .min(Long::compareTo)
                        .orElse(null);
            } else if (!itensRev.isEmpty()) {
                long somaEstimada = 0L;
                boolean possuiEstimativa = false;
                for (SolicitacaoItem item : itensRev) {
                    if (item.getValorUnitarioEstimado() != null) {
                        possuiEstimativa = true;
                        somaEstimada += item.getValorUnitarioEstimado()
                                .multiply(item.getQuantidade())
                                .movePointRight(2)
                                .setScale(0, java.math.RoundingMode.HALF_UP)
                                .longValueExact();
                    }
                }
                if (possuiEstimativa) {
                    valorReferencia = somaEstimada;
                }
            }
        }

        return new SolicitacaoResumoResposta(
                s.getId(),
                s.getTitulo(),
                s.getEscopo(),
                s.getEscopo() == EscopoCompra.SUBSISTEMAS && subsistemas.size() > 1,
                subsistemas.stream().map(SubsistemaFinanceiroResumo::de).toList(),
                rev == null ? null : EventoResumo.de(rev.getEvento()),
                s.getStatus(),
                s.getRevisaoAtual(),
                Resumo.de(s.getSolicitante()),
                s.getCriadaEm(),
                s.getEnviadaEm(),
                s.getAtualizadaEm(),
                autorizado,
                itensRev.size(),
                autorizado ? orcamentosRev.size() : 0,
                valorReferencia,
                capacidadesSolicitacao(ator, s, null));
    }

    private SolicitacaoDetalheResposta montarDetalhe(Usuario ator, SolicitacaoCompra s) {
        return montarDetalhe(ator, s, buscarRevisaoAtual(s));
    }

    private SolicitacaoDetalheResposta montarDetalhe(Usuario ator, SolicitacaoCompra s, RevisaoSolicitacaoCompra rev) {
        int num = s.getRevisaoAtual();
        List<Subsistema> subsistemas = revisoesSubsistemas.listarPorSolicitacao(s.getId()).stream()
                .filter(rs -> rs.getRevisaoSolicitacao() == num)
                .map(RevisaoSubsistema::getSubsistema)
                .toList();
        List<SolicitacaoItem> itensRev = itens.findBySolicitacaoIdAndRevisaoSolicitacaoOrderByIdAsc(s.getId(), num);
        List<OrcamentoCompra> orcamentosRev = orcamentos.listarDaRevisao(s.getId(), num);
        Map<Long, Set<Long>> cobertura = mapearItensCobertos(
                orcamentosRev.stream().map(OrcamentoCompra::getId).toList());
        List<AprovacaoCompra> aprovacoesRev = aprovacoes.listarDaRevisao(s.getId(), num);
        Compra compra = compras.findBySolicitacaoId(s.getId()).orElse(null);

        boolean autorizado = PoliticaFinanceira.valoresAutorizados(ator, s);
        List<ItemSolicitacaoResposta> itensResposta = mapearItens(itensRev, autorizado);
        List<OrcamentoResposta> orcamentosResposta = autorizado
                ? mapearOrcamentos(orcamentosRev, itensRev, cobertura)
                : List.of();
        ResumoAprovacaoResposta aprovacaoResposta = autorizado
                ? montarResumoAprovacao(aprovacoesRev, s.getStatus() == StatusCompra.AGUARDANDO_APROVACAO,
                        buscarCapitaoVigente(), buscarGestorFinanceiroVigente())
                : new ResumoAprovacaoResposta(false, null, false, false, List.of());
        RequisitosEnvioResposta requisitos = autorizado
                ? avaliarRequisitosEnvio(itensRev, orcamentosRev, cobertura)
                : null;
        CompraResumoSolicitacaoResposta compraResposta = montarCompraResumo(compra, orcamentosRev, autorizado);

        return new SolicitacaoDetalheResposta(
                s.getId(),
                s.getTitulo(),
                s.getDescricao(),
                s.getEscopo(),
                s.getEscopo() == EscopoCompra.SUBSISTEMAS && subsistemas.size() > 1,
                subsistemas.stream().map(SubsistemaFinanceiroResumo::de).toList(),
                EventoResumo.de(rev.getEvento()),
                s.getStatus(),
                num,
                Resumo.de(s.getSolicitante()),
                s.getCriadaEm(),
                s.getEnviadaEm(),
                s.getAtualizadaEm(),
                autorizado,
                autorizado ? rev.getObservacoes() : null,
                itensResposta,
                orcamentosResposta,
                aprovacaoResposta,
                requisitos,
                compraResposta,
                capacidadesSolicitacao(ator, s, compra));
    }

    private CompraResumoSolicitacaoResposta montarCompraResumo(Compra compra, List<OrcamentoCompra> orcamentosRev,
            boolean autorizado) {
        if (compra == null) {
            return null;
        }
        if (!autorizado) {
            return new CompraResumoSolicitacaoResposta(
                    compra.getId(),
                    compra.getRevisaoAprovada(),
                    compra.getRealizadaEm(),
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    List.of());
        }
        OrcamentoCompra escolhido = compra.getOrcamentoEscolhidoId() == null ? null
                : orcamentosRev.stream()
                        .filter(o -> o.getId().equals(compra.getOrcamentoEscolhidoId()))
                        .findFirst()
                        .orElseGet(() -> orcamentos.buscarDaRevisao(compra.getOrcamentoEscolhidoId(),
                                compra.getSolicitacaoId(), compra.getRevisaoAprovada()).orElse(null));
        Long valorAprovado = escolhido == null ? null : ValoresBrl.paraCentavos(escolhido.getValorTotal());
        OrcamentoResposta orcamentoEscolhidoDto = escolhido == null ? null
                : new OrcamentoResposta(
                        escolhido.getId(),
                        FornecedorResumo.de(escolhido.getFornecedor()),
                        escolhido.getLinkOrcamento(),
                        ValoresBrl.paraCentavos(escolhido.getValorTotal()),
                        escolhido.getMoeda(),
                        escolhido.getDataCotacao(),
                        escolhido.getObservacoes(),
                        List.of(),
                        true);
        MovimentacaoFinanceira pagAtivo = movimentacoes.buscarAtivaDaCompra(compra.getId()).orElse(null);
        PrevisaoVinculadaResumo previsaoDto = previsoes
                .buscarPorCompraNaoCancelada(compra.getId(), SituacaoPrevisaoFinanceira.CANCELADA)
                .map(PrevisaoVinculadaResumo::de)
                .orElse(null);
        List<MovimentacaoResposta> reembolsosDto = movimentacoes.listarReembolsosDaCompra(compra.getId()).stream()
                .map(MovimentacaoResposta::de)
                .toList();
        return new CompraResumoSolicitacaoResposta(
                compra.getId(),
                compra.getRevisaoAprovada(),
                compra.getRealizadaEm(),
                compra.getDataPrevistaPagamento(),
                valorAprovado,
                pagAtivo == null ? null : ValoresBrl.paraCentavos(pagAtivo.getValor()),
                compra.getReferenciaPagamento(),
                orcamentoEscolhidoDto,
                previsaoDto,
                reembolsosDto);
    }

    private RequisitosEnvioResposta avaliarRequisitosEnvio(List<SolicitacaoItem> itensRev,
            List<OrcamentoCompra> orcamentosRev, Map<Long, Set<Long>> cobertura) {
        Set<Long> itemIds = itensRev.stream().map(SolicitacaoItem::getId).collect(Collectors.toCollection(LinkedHashSet::new));
        Set<Long> fornecedoresValidos = new LinkedHashSet<>();
        Set<Long> itensSemCobertura = new LinkedHashSet<>();

        if (itensRev.isEmpty()) {
            return new RequisitosEnvioResposta(false, 0, MINIMO_FORNECEDORES, List.of());
        }

        for (OrcamentoCompra o : orcamentosRev) {
            Set<Long> cobertos = cobertura.getOrDefault(o.getId(), Set.of());
            boolean moedaValida = "BRL".equalsIgnoreCase(o.getMoeda());
            boolean cobreTodos = cobertos.containsAll(itemIds);
            if (moedaValida && cobreTodos) {
                fornecedoresValidos.add(o.getFornecedor().getId());
            } else {
                for (Long itemId : itemIds) {
                    if (!cobertos.contains(itemId)) {
                        itensSemCobertura.add(itemId);
                    }
                }
            }
        }
        if (orcamentosRev.isEmpty()) {
            itensSemCobertura.addAll(itemIds);
        }

        boolean pronta = !itensRev.isEmpty() && fornecedoresValidos.size() >= MINIMO_FORNECEDORES;
        return new RequisitosEnvioResposta(pronta, fornecedoresValidos.size(), MINIMO_FORNECEDORES,
                List.copyOf(itensSemCobertura));
    }

    private ResumoAprovacaoResposta montarResumoAprovacao(List<AprovacaoCompra> lista, boolean revisaoEmAnalise,
            Usuario capitaoVigente, Usuario financeiroVigente) {
        if (!revisaoEmAnalise) {
            Map<PapelAprovador, AprovacaoCompra> ultimaPorPapel = new HashMap<>();
            for (AprovacaoCompra ap : lista) {
                ultimaPorPapel.put(ap.getPapelAprovador(), ap);
            }
            List<DecisaoAprovacaoResposta> decisoesDto = new ArrayList<>(lista.size());
            for (AprovacaoCompra ap : lista) {
                AprovacaoCompra ultima = ultimaPorPapel.get(ap.getPapelAprovador());
                boolean vigente = ultima == ap;
                boolean substituidaPorTitular = ultima != null
                        && !ap.getAprovador().getId().equals(ultima.getAprovador().getId());
                decisoesDto.add(new DecisaoAprovacaoResposta(
                        ap.getId(),
                        ap.getPapelAprovador(),
                        Resumo.de(ap.getAprovador()),
                        ap.getDecisao(),
                        ap.getOrcamentoId(),
                        ap.getJustificativa(),
                        ap.getDecididoEm(),
                        vigente,
                        substituidaPorTitular));
            }
            return new ResumoAprovacaoResposta(
                    financeiroVigente == null,
                    false,
                    false,
                    false,
                    decisoesDto);
        }

        Map<PapelAprovador, AprovacaoCompra> ultimaDoTitular = new HashMap<>();
        for (AprovacaoCompra ap : lista) {
            Usuario titular = ap.getPapelAprovador() == PapelAprovador.CAPITAO ? capitaoVigente : financeiroVigente;
            if (titular != null && ap.getAprovador().getId().equals(titular.getId())) {
                ultimaDoTitular.put(ap.getPapelAprovador(), ap);
            }
        }

        List<DecisaoAprovacaoResposta> decisoesDto = new ArrayList<>(lista.size());
        for (AprovacaoCompra ap : lista) {
            Usuario titular = ap.getPapelAprovador() == PapelAprovador.CAPITAO ? capitaoVigente : financeiroVigente;
            boolean doTitularAtual = titular != null && ap.getAprovador().getId().equals(titular.getId());
            boolean vigente = doTitularAtual && ultimaDoTitular.get(ap.getPapelAprovador()) == ap;
            boolean substituidaPorTitular = !doTitularAtual;
            decisoesDto.add(new DecisaoAprovacaoResposta(
                    ap.getId(),
                    ap.getPapelAprovador(),
                    Resumo.de(ap.getAprovador()),
                    ap.getDecisao(),
                    ap.getOrcamentoId(),
                    ap.getJustificativa(),
                    ap.getDecididoEm(),
                    vigente,
                    substituidaPorTitular));
        }

        AprovacaoCompra cap = ultimaDoTitular.get(PapelAprovador.CAPITAO);
        AprovacaoCompra fin = ultimaDoTitular.get(PapelAprovador.GESTOR_FINANCEIRO);
        boolean divergencia = cap != null && fin != null
                && cap.getDecisao() == DecisaoAprovacao.APROVADA
                && fin.getDecisao() == DecisaoAprovacao.APROVADA
                && cap.getOrcamentoId() != null
                && !cap.getOrcamentoId().equals(fin.getOrcamentoId());
        return new ResumoAprovacaoResposta(
                financeiroVigente == null,
                divergencia,
                cap == null,
                fin == null,
                decisoesDto);
    }

    private CapacidadesSolicitacaoResposta capacidadesSolicitacao(Usuario ator, SolicitacaoCompra s, Compra compra) {
        boolean podeEditar = PoliticaFinanceira.podeEditarOuGerenciarOrcamentos(ator, s);
        boolean compraPaga = compra != null && compra.getRealizadaEm() != null;
        boolean financeiro = PoliticaFinanceira.isFinanceiro(ator);
        return new CapacidadesSolicitacaoResposta(
                podeEditar,
                podeEditar,
                podeEditar,
                PoliticaFinanceira.podeRetirarDaAnalise(ator, s),
                PoliticaFinanceira.podePrepararNovaRevisao(ator, s, compraPaga),
                s.getStatus() == StatusCompra.AGUARDANDO_APROVACAO
                        && PoliticaFinanceira.papelAprovadorDe(ator) != null,
                PoliticaFinanceira.podeCancelarSolicitacao(ator, s),
                financeiro && s.getStatus() == StatusCompra.APROVADA,
                financeiro && s.getStatus() == StatusCompra.REALIZADA_PAGA,
                financeiro && s.getStatus() == StatusCompra.REALIZADA_PAGA);
    }

    private List<ItemSolicitacaoResposta> mapearItens(List<SolicitacaoItem> itensRev, boolean autorizado) {
        return itensRev.stream()
                .map(i -> new ItemSolicitacaoResposta(
                        i.getId(),
                        i.getDescricao(),
                        i.getQuantidade(),
                        i.getUnidade(),
                        autorizado ? i.getLinkReferencia() : null,
                        autorizado ? ValoresBrl.paraCentavos(i.getValorUnitarioEstimado()) : null,
                        autorizado ? i.getObservacoes() : null))
                .toList();
    }

    private List<OrcamentoResposta> mapearOrcamentos(List<OrcamentoCompra> orcamentosRev,
            List<SolicitacaoItem> itensRev, Map<Long, Set<Long>> cobertura) {
        Set<Long> itemIds = itensRev.stream().map(SolicitacaoItem::getId).collect(Collectors.toSet());
        return orcamentosRev.stream()
                .map(o -> {
                    Set<Long> cobertos = cobertura.getOrDefault(o.getId(), Set.of());
                    boolean cobreTodos = !itemIds.isEmpty() && cobertos.containsAll(itemIds);
                    return new OrcamentoResposta(
                            o.getId(),
                            FornecedorResumo.de(o.getFornecedor()),
                            o.getLinkOrcamento(),
                            ValoresBrl.paraCentavos(o.getValorTotal()),
                            o.getMoeda(),
                            o.getDataCotacao(),
                            o.getObservacoes(),
                            cobertos.stream().sorted().toList(),
                            cobreTodos);
                })
                .toList();
    }

    private Map<Long, Set<Long>> mapearItensCobertos(Collection<Long> orcamentoIds) {
        if (orcamentoIds.isEmpty()) {
            return Map.of();
        }
        return orcamentoItens.findByIdOrcamentoIdIn(orcamentoIds).stream()
                .collect(Collectors.groupingBy(
                        OrcamentoItem::getOrcamentoId,
                        Collectors.mapping(OrcamentoItem::getItemId, Collectors.toCollection(LinkedHashSet::new))));
    }

    private SolicitacaoCompra travarVisivel(Usuario ator, Long id) {
        solicitacoes.travar(id).orElseThrow(() -> new NaoEncontradoException("Solicitação não encontrada."));
        return buscarVisivel(ator, id);
    }

    private SolicitacaoCompra buscarVisivel(Usuario ator, Long id) {
        SolicitacaoCompra solicitacao = solicitacoes.buscarCompleta(id)
                .orElseThrow(() -> new NaoEncontradoException("Solicitação não encontrada."));
        List<Subsistema> subs = revisoesSubsistemas.listarPorSolicitacao(id).stream()
                .filter(rs -> rs.getRevisaoSolicitacao() == solicitacao.getRevisaoAtual())
                .map(RevisaoSubsistema::getSubsistema)
                .toList();
        if (!PoliticaFinanceira.podeVerSolicitacao(ator, solicitacao, subs)) {
            throw new NaoEncontradoException("Solicitação não encontrada.");
        }
        return solicitacao;
    }

    private RevisaoSolicitacaoCompra buscarRevisaoAtual(SolicitacaoCompra s) {
        return revisoes.buscarRevisao(s.getId(), s.getRevisaoAtual())
                .orElseThrow(() -> new NaoEncontradoException("Revisão da Solicitação não encontrada."));
    }

    private static void exigirAutorEdicao(Usuario ator, SolicitacaoCompra s) {
        if (!PoliticaFinanceira.isFinanceiro(ator) && !s.getSolicitante().getId().equals(ator.getId())) {
            throw new AcessoNegadoException("Seu Perfil não permite alterar esta Solicitação.");
        }
    }

    private static void exigirRevisaoPlanejadaAberta(SolicitacaoCompra s, RevisaoSolicitacaoCompra rev) {
        if (s.getStatus() != StatusCompra.PLANEJADA || rev.isEnviada()) {
            throw new ConflitoException("Esta Solicitação não está com Revisão em planejamento aberta para alteração.");
        }
    }

    private List<Subsistema> validarEResolverSubsistemas(Usuario ator, EscopoCompra escopo, List<Long> subsistemaIdsReq) {
        List<Long> ids = deduplicar(subsistemaIdsReq);
        boolean podeGeralOuCompartilhado = PoliticaFinanceira.podeSolicitarEscopoGeralECompartilhado(ator);

        if (escopo == EscopoCompra.GERAL) {
            if (!podeGeralOuCompartilhado) {
                throw new AcessoNegadoException("Seu Perfil não permite abrir Solicitações gerais da equipe.");
            }
            if (!ids.isEmpty()) {
                throw new RegraDeNegocioException(
                        "Solicitação de escopo GERAL não deve informar Subsistemas.",
                        Map.of("erros", Map.of("subsistemaIds", "Deixe subsistemaIds vazio para escopo GERAL.")));
            }
            return List.of();
        }

        if (ids.isEmpty()) {
            throw new RegraDeNegocioException(
                    "Informe pelo menos um Subsistema para Solicitação de escopo SUBSISTEMAS.",
                    Map.of("erros", Map.of("subsistemaIds", "Selecione ao menos um Subsistema.")));
        }

        List<Subsistema> encontrados = equipe.buscarSubsistemas(ids);
        Map<Long, Subsistema> porId = encontrados.stream()
                .collect(Collectors.toMap(Subsistema::getId, Function.identity()));
        List<Subsistema> resolvidos = new ArrayList<>(ids.size());
        for (Long subId : ids) {
            Subsistema sub = porId.get(subId);
            if (sub == null) {
                throw new NaoEncontradoException("Subsistema não encontrado.");
            }
            if (!sub.isAtivo()) {
                throw new RegraDeNegocioException(
                        "O Subsistema precisa estar ativo para receber Solicitações de compra.",
                        Map.of("erros", Map.of("subsistemaIds", sub.getNome() + " está desativado.")));
            }
            resolvidos.add(sub);
        }

        if (!podeGeralOuCompartilhado) {
            if (ator.getSubsistema() == null || ids.size() != 1 || !ids.get(0).equals(ator.getSubsistema().getId())) {
                throw new AcessoNegadoException(
                        "Líder e Membro só podem solicitar compras exclusivas do próprio Subsistema.");
            }
        }
        return resolvidos;
    }

    private EventoFinanceiroRef resolverEvento(Long eventoId) {
        if (eventoId == null) {
            return null;
        }
        return eventos.findById(eventoId)
                .orElseThrow(() -> new NaoEncontradoException("Evento não encontrado."));
    }

    private Fornecedor exigirFornecedorAtivo(Long fornecedorId) {
        Fornecedor fornecedor = fornecedores.findById(fornecedorId)
                .orElseThrow(() -> new NaoEncontradoException("Fornecedor não encontrado."));
        if (!fornecedor.isAtivo()) {
            throw new RegraDeNegocioException(
                    "O Fornecedor selecionado está desativado.",
                    Map.of("erros", Map.of("fornecedorId", "Escolha um Fornecedor ativo.")));
        }
        return fornecedor;
    }

    private Map<Long, SolicitacaoItem> mapearItensDaRevisao(Long solicitacaoId, int revisao) {
        return itens.findBySolicitacaoIdAndRevisaoSolicitacaoOrderByIdAsc(solicitacaoId, revisao).stream()
                .collect(Collectors.toMap(SolicitacaoItem::getId, Function.identity(), (a, b) -> a, LinkedHashMap::new));
    }

    private List<Long> validarItemIdsDaRevisao(List<Long> itemIdsReq, Map<Long, SolicitacaoItem> itensDaRevisao) {
        List<Long> ids = deduplicar(itemIdsReq);
        for (Long itemId : ids) {
            if (!itensDaRevisao.containsKey(itemId)) {
                throw new RegraDeNegocioException(
                        "Um ou mais itens informados não pertencem à Revisão atual da Solicitação.",
                        Map.of("erros", Map.of("itemIds", "Item #" + itemId + " inválido para esta Revisão.")));
            }
        }
        return ids;
    }

    private void salvarCoberturaItens(Long orcamentoId, Long solicitacaoId, int revisao, List<Long> itemIds,
            Map<Long, SolicitacaoItem> itensDaRevisao) {
        List<OrcamentoItem> lista = new ArrayList<>(itemIds.size());
        for (Long itemId : itemIds) {
            SolicitacaoItem item = itensDaRevisao.get(itemId);
            lista.add(new OrcamentoItem(orcamentoId, itemId, solicitacaoId, revisao, item.getQuantidade()));
        }
        orcamentoItens.saveAllAndFlush(lista);
    }

    private void salvarSubsistemasDaRevisao(Long solicitacaoId, int revisao, List<Subsistema> subsistemas) {
        if (subsistemas.isEmpty()) {
            return;
        }
        List<RevisaoSubsistema> lista = subsistemas.stream()
                .map(sub -> new RevisaoSubsistema(solicitacaoId, revisao, sub))
                .toList();
        revisoesSubsistemas.saveAllAndFlush(lista);
    }

    private Usuario buscarCapitaoVigente() {
        return equipe.listarUsuariosCompletos().stream()
                .filter(u -> u.isAtivo() && u.getPerfil() == Perfil.CAPITAO_ADMIN)
                .findFirst()
                .orElse(null);
    }

    private Usuario buscarGestorFinanceiroVigente() {
        return equipe.listarUsuariosCompletos().stream()
                .filter(Usuario::isGestorFinanceiro)
                .findFirst()
                .orElse(null);
    }

    private static List<Subsistema> subsistemasParaCriacao(Usuario ator, List<Subsistema> todos) {
        if (PoliticaFinanceira.podeSolicitarEscopoGeralECompartilhado(ator)) {
            return todos.stream().filter(Subsistema::isAtivo).toList();
        }
        if ((ator.getPerfil() == Perfil.LIDER || ator.getPerfil() == Perfil.MEMBRO)
                && ator.getSubsistema() != null && ator.getSubsistema().isAtivo()) {
            return todos.stream()
                    .filter(s -> s.getId().equals(ator.getSubsistema().getId()))
                    .toList();
        }
        return List.of();
    }

    private static boolean contemTermo(SolicitacaoCompra s, String termo) {
        if (s.getTitulo().toLowerCase(Locale.ROOT).contains(termo)) {
            return true;
        }
        return s.getDescricao() != null && s.getDescricao().toLowerCase(Locale.ROOT).contains(termo);
    }

    private static String chave(Long solicitacaoId, int revisao) {
        return solicitacaoId + ":" + revisao;
    }

    private static List<Long> deduplicar(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return List.copyOf(new LinkedHashSet<>(ids));
    }

    private static String normalizar(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }
}
