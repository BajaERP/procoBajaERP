package com.procobajaerp.backend.atividades.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.procobajaerp.backend.atividades.domain.AlocacaoSprint;
import com.procobajaerp.backend.atividades.domain.Atividade;
import com.procobajaerp.backend.atividades.domain.DesfechoAlocacao;
import com.procobajaerp.backend.atividades.domain.EstadoAtividade;
import com.procobajaerp.backend.atividades.domain.EstimativaFibonacci;
import com.procobajaerp.backend.atividades.domain.HistoricoPlanejamentoAtividade;
import com.procobajaerp.backend.atividades.domain.HistoricoStatusAtividade;
import com.procobajaerp.backend.atividades.domain.PoliticaAtividades;
import com.procobajaerp.backend.atividades.domain.RequisitoAlocacaoPendente;
import com.procobajaerp.backend.atividades.domain.SituacaoSprint;
import com.procobajaerp.backend.atividades.domain.Sprint;
import com.procobajaerp.backend.atividades.domain.TipoDestinoAlocacao;
import com.procobajaerp.backend.atividades.domain.TipoEntradaSprint;
import com.procobajaerp.backend.atividades.dto.AlertasSprintResumo;
import com.procobajaerp.backend.atividades.dto.AlocarAtividadeRequisicao;
import com.procobajaerp.backend.atividades.dto.AlocacaoAtualResumo;
import com.procobajaerp.backend.atividades.dto.AlocacaoCriadaResposta;
import com.procobajaerp.backend.atividades.dto.AlocacaoCriadaResposta.AlocacaoResumo;
import com.procobajaerp.backend.atividades.dto.AlocacaoCriadaResposta.AtividadeAlocadaResumo;
import com.procobajaerp.backend.atividades.dto.CapacidadesSprintResposta;
import com.procobajaerp.backend.atividades.dto.DestinoAlocacaoRequisicao;
import com.procobajaerp.backend.atividades.dto.DestinoPassagemResumo;
import com.procobajaerp.backend.atividades.dto.EditarSprintRequisicao;
import com.procobajaerp.backend.atividades.dto.EncerrarSprintRequisicao;
import com.procobajaerp.backend.atividades.dto.EncerrarSprintRequisicao.DestinoPendenciaRequisicao;
import com.procobajaerp.backend.atividades.dto.IniciarSprintRequisicao;
import com.procobajaerp.backend.atividades.dto.PassagemSprintResposta;
import com.procobajaerp.backend.atividades.dto.PlanejarSprintRequisicao;
import com.procobajaerp.backend.atividades.dto.ResultadoSprintResposta;
import com.procobajaerp.backend.atividades.dto.ResultadoSprintResposta.CabecalhoSprintResultado;
import com.procobajaerp.backend.atividades.dto.ResultadoSprintResposta.ItemResultadoPassagem;
import com.procobajaerp.backend.atividades.dto.ResultadoSprintResposta.ItemResultadoRetirada;
import com.procobajaerp.backend.atividades.dto.ResultadoSprintResposta.ResumoResultadoSprint;
import com.procobajaerp.backend.atividades.dto.ResumoPassagensSprint;
import com.procobajaerp.backend.atividades.dto.RetiradaAlocacaoResposta;
import com.procobajaerp.backend.atividades.dto.RetiradaAlocacaoResposta.AtividadeResumoRetirada;
import com.procobajaerp.backend.atividades.dto.RetirarAlocacaoRequisicao;
import com.procobajaerp.backend.atividades.dto.SprintDetalheResposta;
import com.procobajaerp.backend.atividades.dto.SprintResumo;
import com.procobajaerp.backend.atividades.dto.SprintResumoDetalhadoResposta;
import com.procobajaerp.backend.atividades.repository.AlocacaoSprintRepository;
import com.procobajaerp.backend.atividades.repository.AtividadeRepository;
import com.procobajaerp.backend.atividades.repository.HistoricoPlanejamentoAtividadeRepository;
import com.procobajaerp.backend.atividades.repository.HistoricoStatusAtividadeRepository;
import com.procobajaerp.backend.atividades.repository.SprintRepository;
import com.procobajaerp.backend.equipe.domain.Usuario;
import com.procobajaerp.backend.equipe.dto.Resumo;
import com.procobajaerp.backend.equipe.service.CatalogoEquipeService;
import com.procobajaerp.backend.shared.AcessoNegadoException;
import com.procobajaerp.backend.shared.CalendarioConfig;
import com.procobajaerp.backend.shared.ConflitoException;
import com.procobajaerp.backend.shared.NaoEncontradoException;
import com.procobajaerp.backend.shared.RegraDeNegocioException;

import tools.jackson.databind.json.JsonMapper;

/** Planejamento, ciclo de vida, Alocações, retiradas, transferências e encerramento de Sprints (Módulo 02). */
@Service
@Transactional
public class SprintService {

    private final SprintRepository sprints;
    private final AtividadeRepository atividades;
    private final AlocacaoSprintRepository alocacoes;
    private final HistoricoStatusAtividadeRepository historicoStatus;
    private final HistoricoPlanejamentoAtividadeRepository historicoPlanejamento;
    private final CatalogoEquipeService equipe;
    private final JsonMapper json;
    private final Clock relogio;

    public SprintService(SprintRepository sprints, AtividadeRepository atividades,
            AlocacaoSprintRepository alocacoes, HistoricoStatusAtividadeRepository historicoStatus,
            HistoricoPlanejamentoAtividadeRepository historicoPlanejamento, CatalogoEquipeService equipe,
            JsonMapper json, Clock relogio) {
        this.sprints = sprints;
        this.atividades = atividades;
        this.alocacoes = alocacoes;
        this.historicoStatus = historicoStatus;
        this.historicoPlanejamento = historicoPlanejamento;
        this.equipe = equipe;
        this.json = json;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public List<SprintResumoDetalhadoResposta> listar(Long atorId, SituacaoSprint situacao) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        boolean gestor = PoliticaAtividades.podeGerenciarSprints(ator);
        List<Sprint> todas = MapeadoresAtividades.ordenarSprints(sprints.listarCompletas());
        Sprint emAndamento = todas.stream()
                .filter(s -> s.getSituacao() == SituacaoSprint.EM_ANDAMENTO)
                .findFirst()
                .orElse(null);

        List<Sprint> filtradas = situacao == null ? todas
                : todas.stream().filter(s -> s.getSituacao() == situacao).toList();
        if (filtradas.isEmpty()) {
            return List.of();
        }

        List<Long> sprintIds = filtradas.stream().map(Sprint::getId).toList();
        Map<Long, List<AlocacaoSprint>> passagensPorSprint = alocacoes.listarComAtividadePorSprints(sprintIds).stream()
                .filter(al -> PoliticaAtividades.podeVer(ator, al.getAtividade()))
                .collect(Collectors.groupingBy(al -> al.getSprint().getId()));

        return filtradas.stream()
                .filter(s -> gestor || !passagensPorSprint.getOrDefault(s.getId(), List.of()).isEmpty())
                .map(s -> resumoDetalhado(ator, s, passagensPorSprint.getOrDefault(s.getId(), List.of()), emAndamento))
                .toList();
    }

    @Transactional(readOnly = true)
    public SprintDetalheResposta buscar(Long atorId, Long id) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        Sprint sprint = sprints.buscarCompleta(id)
                .orElseThrow(() -> new NaoEncontradoException("Sprint não encontrada."));
        Sprint emAndamento = sprints.findFirstByIniciadaEmIsNotNullAndEncerradaEmIsNull().orElse(null);
        List<AlocacaoSprint> passagensVisiveis = alocacoes.listarCompletasPorSprint(id).stream()
                .filter(al -> PoliticaAtividades.podeVer(ator, al.getAtividade()))
                .toList();
        if (!PoliticaAtividades.podeGerenciarSprints(ator) && passagensVisiveis.isEmpty()) {
            throw new NaoEncontradoException("Sprint não encontrada.");
        }

        return new SprintDetalheResposta(
                sprint.getId(),
                sprint.getNome(),
                sprint.getObjetivo(),
                sprint.getInicio(),
                sprint.getFim(),
                sprint.getIniciadaEm(),
                sprint.getEncerradaEm(),
                sprint.getSituacao(),
                Resumo.de(sprint.getCriadaPor()),
                Resumo.de(sprint.getIniciadaPor()),
                Resumo.de(sprint.getEncerradaPor()),
                resumoPassagens(passagensVisiveis),
                alertas(sprint),
                capacidades(ator, sprint, emAndamento),
                passagensVisiveis.stream().map(SprintService::passagemResposta).toList());
    }

    @Transactional(readOnly = true)
    public ResultadoSprintResposta resultado(Long atorId, Long id) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        Sprint sprint = sprints.buscarCompleta(id)
                .orElseThrow(() -> new NaoEncontradoException("Sprint não encontrada."));
        List<AlocacaoSprint> passagensVisiveis = alocacoes.listarCompletasPorSprint(id).stream()
                .filter(al -> PoliticaAtividades.podeVer(ator, al.getAtividade()))
                .toList();
        if (!PoliticaAtividades.podeGerenciarSprints(ator) && passagensVisiveis.isEmpty()) {
            throw new NaoEncontradoException("Sprint não encontrada.");
        }
        return montarResultado(sprint, passagensVisiveis);
    }

    public SprintResumoDetalhadoResposta planejar(Long atorId, PlanejarSprintRequisicao dados) {
        Usuario ator = exigirGestaoDeSprints(atorId);
        LocalDate inicio = dados.inicio();
        LocalDate fim = dados.fim() == null ? inicio.plusDays(14) : dados.fim();
        validarPeriodo(inicio, fim);

        Sprint salva = sprints.save(new Sprint(
                dados.nome().strip(),
                MapeadoresAtividades.normalizarTexto(dados.objetivo()),
                inicio,
                fim,
                ator,
                OffsetDateTime.now()));
        Sprint emAndamento = sprints.findFirstByIniciadaEmIsNotNullAndEncerradaEmIsNull().orElse(null);
        return resumoDetalhado(ator, salva, List.of(), emAndamento);
    }

    public SprintResumoDetalhadoResposta editar(Long atorId, Long id, EditarSprintRequisicao dados) {
        Usuario ator = exigirGestaoDeSprints(atorId);
        sprints.travar(id)
                .orElseThrow(() -> new NaoEncontradoException("Sprint não encontrada."));
        Sprint sprint = sprints.buscarCompleta(id)
                .orElseThrow(() -> new NaoEncontradoException("Sprint não encontrada."));
        if (sprint.getSituacao() == SituacaoSprint.ENCERRADA) {
            throw new ConflitoException("Uma Sprint encerrada não pode ser editada.");
        }
        if (sprint.getSituacao() == SituacaoSprint.EM_ANDAMENTO && !dados.inicio().equals(sprint.getInicio())) {
            throw new RegraDeNegocioException(
                    "A data de início prevista não pode ser alterada depois que a Sprint foi iniciada.",
                    Map.of("erros", Map.of("inicio", "O início previsto permanece fixo após iniciar a Sprint.")));
        }
        validarPeriodo(dados.inicio(), dados.fim());
        sprint.atualizarPlanejamento(dados.nome().strip(), MapeadoresAtividades.normalizarTexto(dados.objetivo()),
                dados.inicio(), dados.fim());

        Sprint emAndamento = sprints.findFirstByIniciadaEmIsNotNullAndEncerradaEmIsNull().orElse(null);
        List<AlocacaoSprint> passagens = alocacoes.listarCompletasPorSprint(id);
        return resumoDetalhado(ator, sprint, passagens, emAndamento);
    }

    public SprintResumoDetalhadoResposta iniciar(Long atorId, Long id, IniciarSprintRequisicao dados) {
        Usuario ator = exigirGestaoDeSprints(atorId);
        if (dados == null || !Boolean.TRUE.equals(dados.confirmacao())) {
            throw new RegraDeNegocioException(
                    "Confirme o início da Sprint para prosseguir.",
                    Map.of("erros", Map.of("confirmacao", "É obrigatório confirmar o início da Sprint.")));
        }

        Sprint sprint = sprints.travar(id)
                .orElseThrow(() -> new NaoEncontradoException("Sprint não encontrada."));
        if (sprint.getSituacao() == SituacaoSprint.ENCERRADA) {
            throw new ConflitoException("Esta Sprint já foi encerrada e não pode ser iniciada novamente.");
        }
        if (sprint.getSituacao() == SituacaoSprint.EM_ANDAMENTO) {
            throw new ConflitoException("Esta Sprint já está em andamento.",
                    Map.of("sprintEmAndamentoId", sprint.getId()));
        }

        sprints.findFirstByIniciadaEmIsNotNullAndEncerradaEmIsNull().ifPresent(ativa -> {
            throw new ConflitoException(
                    "Já existe uma Sprint em andamento (" + ativa.getNome() + "). Encerre-a antes de iniciar outra.",
                    Map.of("sprintEmAndamentoId", ativa.getId()));
        });

        sprint.iniciar(ator, OffsetDateTime.now());
        try {
            sprints.flush();
        } catch (DataIntegrityViolationException ex) {
            if (causouRestricao(ex, "ux_sprint_em_andamento")) {
                throw new ConflitoException(
                        "Já existe uma Sprint em andamento. Encerre-a antes de iniciar outra.");
            }
            throw ex;
        }

        List<AlocacaoSprint> passagens = alocacoes.listarCompletasPorSprint(id);
        return resumoDetalhado(ator, sprint, passagens, sprint);
    }

    public AlocacaoCriadaResposta alocar(Long atorId, Long sprintId, AlocarAtividadeRequisicao dados) {
        exigirGestaoDeSprints(atorId);
        Sprint sprint = sprints.travar(sprintId)
                .orElseThrow(() -> new NaoEncontradoException("Sprint não encontrada."));
        if (sprint.getSituacao() == SituacaoSprint.ENCERRADA) {
            throw new ConflitoException("Não é possível alocar Atividades em uma Sprint encerrada.");
        }

        atividades.travar(dados.atividadeId())
                .orElseThrow(() -> new NaoEncontradoException("Atividade não encontrada."));
        Atividade atividade = atividades.buscarCompleta(dados.atividadeId())
                .orElseThrow(() -> new NaoEncontradoException("Atividade não encontrada."));
        if (atividade.isArquivada()) {
            throw new ConflitoException("Atividades arquivadas não podem ser alocadas em Sprint.");
        }

        alocacoes.buscarAbertaDaAtividade(atividade.getId()).ifPresent(aberta -> {
            throw new ConflitoException(
                    "A Atividade já possui uma Alocação aberta na Sprint " + aberta.getSprint().getNome() + ".",
                    Map.of("alocacaoAtualId", aberta.getId()));
        });

        validarRequisitosDeAlocacao(atividade);

        AlocacaoSprint nova = alocacoes.save(
                new AlocacaoSprint(atividade, sprint, TipoEntradaSprint.INICIAL, OffsetDateTime.now()));
        try {
            alocacoes.flush();
        } catch (DataIntegrityViolationException ex) {
            if (causouRestricao(ex, "ux_atividades_sprints_uma_aberta")) {
                throw new ConflitoException("A Atividade já possui uma Alocação aberta em outra Sprint.");
            }
            throw ex;
        }

        return new AlocacaoCriadaResposta(
                new AlocacaoResumo(
                        nova.getId(),
                        nova.getOrigem(),
                        nova.getEntradaEm(),
                        nova.getSaidaEm(),
                        nova.getDesfecho(),
                        SprintResumo.de(sprint)),
                new AtividadeAlocadaResumo(
                        atividade.getId(),
                        atividade.getTitulo(),
                        atividade.getStatus(),
                        atividade.getPrioridade(),
                        atividade.getEstimativaFibonacci(),
                        atividade.getPrazo(),
                        atividade.isCompartilhada(),
                        MapeadoresAtividades.subsistemasOrdenados(atividade),
                        MapeadoresAtividades.responsaveisOrdenados(atividade)));
    }

    public RetiradaAlocacaoResposta retirar(Long atorId, Long sprintId, Long atividadeId,
            RetirarAlocacaoRequisicao dados) {
        Usuario ator = exigirGestaoDeSprints(atorId);
        DestinoAlocacaoRequisicao destino = dados.destino();
        if (destino.tipo() == TipoDestinoAlocacao.BACKLOG && destino.sprintId() != null) {
            throw new RegraDeNegocioException(
                    "Não informe sprintId quando o destino da retirada for BACKLOG.",
                    Map.of("erros", Map.of("destino.sprintId", "Remova o identificador da Sprint para retornar ao Backlog.")));
        }
        if (destino.tipo() == TipoDestinoAlocacao.SPRINT && destino.sprintId() == null) {
            throw new RegraDeNegocioException(
                    "Informe a Sprint planejada de destino para a retirada.",
                    Map.of("erros", Map.of("destino.sprintId", "Selecione uma Sprint planejada de destino.")));
        }
        if (destino.tipo() == TipoDestinoAlocacao.SPRINT && destino.sprintId().equals(sprintId)) {
            throw new RegraDeNegocioException(
                    "A Sprint de destino deve ser diferente da Sprint atual.",
                    Map.of("erros", Map.of("destino.sprintId", "Escolha outra Sprint planejada ou o Backlog.")));
        }

        Set<Long> sprintsParaTravar = new TreeSet<>();
        sprintsParaTravar.add(sprintId);
        if (destino.tipo() == TipoDestinoAlocacao.SPRINT) {
            sprintsParaTravar.add(destino.sprintId());
        }
        Map<Long, Sprint> sprintsTravadas = sprints.travarPorIds(sprintsParaTravar).stream()
                .collect(Collectors.toMap(Sprint::getId, Function.identity()));

        Sprint sprintAtual = sprintsTravadas.get(sprintId);
        if (sprintAtual == null) {
            throw new NaoEncontradoException("Sprint não encontrada.");
        }
        if (sprintAtual.getSituacao() == SituacaoSprint.ENCERRADA) {
            throw new ConflitoException("Não é possível retirar Atividades de uma Sprint já encerrada.");
        }

        Sprint destinoSprint = null;
        if (destino.tipo() == TipoDestinoAlocacao.SPRINT) {
            destinoSprint = sprintsTravadas.get(destino.sprintId());
            if (destinoSprint == null) {
                throw new RegraDeNegocioException(
                        "A Sprint de destino (#" + destino.sprintId() + ") não existe.",
                        Map.of("erros", Map.of("destino.sprintId", "Escolha uma Sprint planejada válida.")));
            }
            if (destinoSprint.getSituacao() != SituacaoSprint.PLANEJADA) {
                throw new RegraDeNegocioException(
                        "A Sprint de destino (#" + destinoSprint.getId()
                                + ") precisa estar na situação PLANEJADA.",
                        Map.of("erros", Map.of("destino.sprintId", "Escolha uma Sprint planejada.")));
            }
        }

        atividades.travar(atividadeId)
                .orElseThrow(() -> new NaoEncontradoException("Atividade não encontrada."));
        Atividade atividade = atividades.buscarCompleta(atividadeId)
                .orElseThrow(() -> new NaoEncontradoException("Atividade não encontrada."));

        AlocacaoSprint aberta = alocacoes.buscarAbertaDaAtividade(atividadeId).orElse(null);
        if (aberta == null || !aberta.getSprint().getId().equals(sprintId)) {
            throw new NaoEncontradoException("A Atividade não possui Alocação aberta nesta Sprint.");
        }
        if (atividade.getStatus() == EstadoAtividade.CONCLUIDA) {
            throw new ConflitoException("Atividades concluídas não podem ser retiradas da Sprint.");
        }
        if (destinoSprint != null) {
            validarRequisitosDeAlocacao(atividade);
        }

        String motivo = dados.motivo().strip();
        OffsetDateTime agora = OffsetDateTime.now();
        aberta.retirarAntesDoEncerramento(ator, motivo, agora);
        // Fecha a passagem anterior antes de abrir outra para respeitar ux_atividades_sprints_uma_aberta.
        alocacoes.flush();

        AlocacaoSprint novaAlocacao = null;
        if (destinoSprint != null) {
            novaAlocacao = alocacoes.save(new AlocacaoSprint(
                    atividade, destinoSprint, TipoEntradaSprint.TRANSFERENCIA, aberta.getId(), ator, motivo, agora));
            alocacoes.flush();
        }

        List<AlocacaoSprint> historicoAtividade = alocacoes.listarPorAtividade(atividadeId);
        Map<Long, AlocacaoSprint> porId = historicoAtividade.stream()
                .collect(Collectors.toMap(AlocacaoSprint::getId, Function.identity()));
        SprintResumo sprintOrigem = historicoAtividade.isEmpty()
                ? SprintResumo.de(sprintAtual)
                : SprintResumo.de(historicoAtividade.get(0).getSprint());
        int transferencias = (int) historicoAtividade.stream()
                .filter(al -> al.getOrigem() == TipoEntradaSprint.TRANSFERENCIA)
                .count();

        DestinoPassagemResumo resumoDestino = destinoSprint == null
                ? new DestinoPassagemResumo(TipoDestinoAlocacao.BACKLOG, null)
                : new DestinoPassagemResumo(TipoDestinoAlocacao.SPRINT, SprintResumo.de(destinoSprint));

        ItemResultadoRetirada passagemEncerrada = new ItemResultadoRetirada(
                aberta.getId(),
                atividade.getId(),
                atividade.getTitulo(),
                aberta.getOrigem(),
                aberta.getTransferidaDaAlocacaoId(),
                sprintOrigem,
                MapeadoresAtividades.transferidaPorDaPassagem(aberta, porId),
                MapeadoresAtividades.motivoEntradaDaPassagem(aberta, porId),
                aberta.getDesfecho(),
                aberta.getEstadoNoEncerramento(),
                atividade.getStatus(),
                false,
                atividade.getPrazo(),
                aberta.getEntradaEm(),
                aberta.getSaidaEm(),
                Resumo.de(ator),
                motivo,
                resumoDestino);

        AlocacaoAtualResumo novaAlocacaoResumo = AlocacaoAtualResumo.de(novaAlocacao);
        return new RetiradaAlocacaoResposta(
                passagemEncerrada,
                novaAlocacaoResumo,
                new AtividadeResumoRetirada(
                        atividade.getId(),
                        atividade.getTitulo(),
                        atividade.getStatus(),
                        atividade.getPrazo(),
                        transferencias,
                        novaAlocacaoResumo));
    }

    public ResultadoSprintResposta encerrar(Long atorId, Long sprintId, EncerrarSprintRequisicao dados) {
        Usuario ator = exigirGestaoDeSprints(atorId);
        if (dados == null || !Boolean.TRUE.equals(dados.confirmacao())) {
            throw new RegraDeNegocioException(
                    "Confirme o encerramento da Sprint para prosseguir.",
                    Map.of("erros", Map.of("confirmacao", "É obrigatório confirmar o encerramento da Sprint.")));
        }

        List<DestinoPendenciaRequisicao> informados = dados.destinosPendencias() == null
                ? List.of()
                : dados.destinosPendencias();

        Set<Long> sprintsParaTravar = new TreeSet<>();
        sprintsParaTravar.add(sprintId);
        for (DestinoPendenciaRequisicao item : informados) {
            if (item.destino() != null && item.destino().sprintId() != null) {
                sprintsParaTravar.add(item.destino().sprintId());
            }
        }
        Map<Long, Sprint> sprintsTravadas = sprints.travarPorIds(sprintsParaTravar).stream()
                .collect(Collectors.toMap(Sprint::getId, Function.identity()));

        Sprint sprint = sprintsTravadas.get(sprintId);
        if (sprint == null) {
            throw new NaoEncontradoException("Sprint não encontrada.");
        }
        if (sprint.getSituacao() == SituacaoSprint.PLANEJADA) {
            throw new ConflitoException("Esta Sprint ainda não foi iniciada e não pode ser encerrada.");
        }
        if (sprint.getSituacao() == SituacaoSprint.ENCERRADA) {
            throw new ConflitoException("Esta Sprint já foi encerrada.");
        }

        List<Long> atividadeIdsAbertas = alocacoes.listarIdsAtividadesAbertasPorSprint(sprintId);
        if (!atividadeIdsAbertas.isEmpty()) {
            atividades.travarPorIds(atividadeIdsAbertas);
        }
        List<AlocacaoSprint> abertas = alocacoes.listarAbertasCompletasPorSprint(sprintId);

        List<AlocacaoSprint> concluidas = new ArrayList<>();
        List<AlocacaoSprint> pendentes = new ArrayList<>();
        Map<Long, AlocacaoSprint> pendentePorAtividade = new LinkedHashMap<>();
        for (AlocacaoSprint passagem : abertas) {
            if (passagem.getAtividade().getStatus() == EstadoAtividade.CONCLUIDA) {
                concluidas.add(passagem);
            } else {
                pendentes.add(passagem);
                pendentePorAtividade.put(passagem.getAtividade().getId(), passagem);
            }
        }

        Map<Long, DestinoPendenciaRequisicao> destinoPorAtividade = validarDestinosEncerramento(
                sprintId, informados, pendentes, pendentePorAtividade, sprintsTravadas);

        OffsetDateTime agora = OffsetDateTime.now();
        sprint.encerrar(ator, agora);
        for (AlocacaoSprint passagem : concluidas) {
            passagem.encerrarNaSprint(EstadoAtividade.CONCLUIDA, ator, agora);
        }
        for (AlocacaoSprint passagem : pendentes) {
            passagem.encerrarNaSprint(passagem.getAtividade().getStatus(), ator, agora);
        }
        // Encerra todas as alocações abertas antes de abrir as transferências na Sprint futura.
        alocacoes.flush();

        for (AlocacaoSprint passagem : pendentes) {
            Atividade atividade = passagem.getAtividade();
            DestinoPendenciaRequisicao item = destinoPorAtividade.get(atividade.getId());
            if (item.destino().tipo() == TipoDestinoAlocacao.SPRINT) {
                Sprint destinoSprint = sprintsTravadas.get(item.destino().sprintId());
                alocacoes.save(new AlocacaoSprint(
                        atividade, destinoSprint, TipoEntradaSprint.TRANSFERENCIA,
                        passagem.getId(), ator, null, agora));
            }
            if (item.novoPrazo() != null && !item.novoPrazo().equals(atividade.getPrazo())) {
                String anterior = atividade.getPrazo() == null ? null : atividade.getPrazo().toString();
                String novo = item.novoPrazo().toString();
                Map<String, Object> antes = new LinkedHashMap<>();
                antes.put("prazo", anterior);
                Map<String, Object> depois = new LinkedHashMap<>();
                depois.put("prazo", novo);
                historicoPlanejamento.save(new HistoricoPlanejamentoAtividade(
                        atividade, ator, json.writeValueAsString(antes), json.writeValueAsString(depois), agora));
                atividade.atualizarPrazo(item.novoPrazo(), agora);
            }
        }
        alocacoes.flush();
        sprints.flush();

        List<AlocacaoSprint> todasDaSprint = alocacoes.listarCompletasPorSprint(sprintId);
        return montarResultado(sprint, todasDaSprint);
    }

    private static Map<Long, DestinoPendenciaRequisicao> validarDestinosEncerramento(
            Long sprintId,
            List<DestinoPendenciaRequisicao> informados,
            List<AlocacaoSprint> pendentes,
            Map<Long, AlocacaoSprint> pendentePorAtividade,
            Map<Long, Sprint> sprintsTravadas) {
        Map<Long, DestinoPendenciaRequisicao> destinoPorAtividade = new LinkedHashMap<>();
        List<Map<String, Object>> pendenciasInvalidas = new ArrayList<>();
        Map<String, String> erros = new LinkedHashMap<>();

        for (DestinoPendenciaRequisicao item : informados) {
            Long atvId = item.atividadeId();
            if (destinoPorAtividade.containsKey(atvId)) {
                registrarPendenciaInvalida(pendenciasInvalidas, erros, atvId,
                        "destinosPendencias[" + atvId + "]",
                        "A Atividade pendente foi informada mais de uma vez.");
                continue;
            }
            if (!pendentePorAtividade.containsKey(atvId)) {
                registrarPendenciaInvalida(pendenciasInvalidas, erros, atvId,
                        "destinosPendencias[" + atvId + "]",
                        "A Atividade informada não é uma pendência aberta desta Sprint.");
                continue;
            }

            DestinoAlocacaoRequisicao destino = item.destino();
            if (destino.tipo() == TipoDestinoAlocacao.BACKLOG) {
                if (destino.sprintId() != null) {
                    registrarPendenciaInvalida(pendenciasInvalidas, erros, atvId,
                            "destinosPendencias[" + atvId + "].sprintId",
                            "Não informe sprintId quando o destino for BACKLOG.");
                    continue;
                }
            } else {
                if (destino.sprintId() == null) {
                    registrarPendenciaInvalida(pendenciasInvalidas, erros, atvId,
                            "destinosPendencias[" + atvId + "].sprintId",
                            "Informe a Sprint planejada de destino.");
                    continue;
                }
                if (destino.sprintId().equals(sprintId)) {
                    registrarPendenciaInvalida(pendenciasInvalidas, erros, atvId,
                            "destinosPendencias[" + atvId + "].sprintId",
                            "Não é possível transferir uma pendência para a própria Sprint encerrada.");
                    continue;
                }
                Sprint destinoSprint = sprintsTravadas.get(destino.sprintId());
                if (destinoSprint == null) {
                    registrarPendenciaInvalida(pendenciasInvalidas, erros, atvId,
                            "destinosPendencias[" + atvId + "].sprintId",
                            "A Sprint de destino (#" + destino.sprintId() + ") não foi encontrada.");
                    continue;
                }
                if (destinoSprint.getSituacao() != SituacaoSprint.PLANEJADA) {
                    registrarPendenciaInvalida(pendenciasInvalidas, erros, atvId,
                            "destinosPendencias[" + atvId + "].sprintId",
                            "A Sprint de destino (#" + destinoSprint.getId()
                                    + ") deve estar na situação PLANEJADA.");
                    continue;
                }
                Atividade atividade = pendentePorAtividade.get(atvId).getAtividade();
                LocalDate prazoEfetivo = item.novoPrazo() != null ? item.novoPrazo() : atividade.getPrazo();
                List<RequisitoAlocacaoPendente> faltantes = requisitosPendentes(atividade, prazoEfetivo);
                if (!faltantes.isEmpty()) {
                    String resumoFaltantes = faltantes.stream().map(Enum::name).collect(Collectors.joining(", "));
                    String motivo = "A Atividade não atende aos requisitos mínimos para transferência para Sprint ("
                            + resumoFaltantes + ").";
                    pendenciasInvalidas.add(Map.of(
                            "atividadeId", atvId,
                            "motivo", motivo,
                            "requisitosFaltantes", List.copyOf(faltantes)));
                    erros.putIfAbsent("destinosPendencias[" + atvId + "]",
                            "A Atividade não atende aos requisitos mínimos para transferência ("
                                    + resumoFaltantes + "); complete os requisitos ou envie para o Backlog.");
                    continue;
                }
            }
            destinoPorAtividade.put(atvId, item);
        }

        for (AlocacaoSprint pendente : pendentes) {
            Long atvId = pendente.getAtividade().getId();
            if (!destinoPorAtividade.containsKey(atvId)
                    && !erros.containsKey("destinosPendencias[" + atvId + "]")
                    && !erros.containsKey("destinosPendencias[" + atvId + "].sprintId")) {
                registrarPendenciaInvalida(pendenciasInvalidas, erros, atvId,
                        "destinosPendencias[" + atvId + "]",
                        "Informe o destino da pendência (Backlog ou Sprint planejada).");
            }
        }

        if (!pendenciasInvalidas.isEmpty()) {
            throw new RegraDeNegocioException(
                    "Não foi possível encerrar a Sprint porque existem pendências sem destino válido. "
                            + "Nenhuma alteração foi salva.",
                    Map.of("pendenciasInvalidas", pendenciasInvalidas, "erros", erros));
        }
        return destinoPorAtividade;
    }

    private static void registrarPendenciaInvalida(List<Map<String, Object>> invalidas, Map<String, String> erros,
            Long atividadeId, String campo, String motivo) {
        invalidas.add(Map.of("atividadeId", atividadeId, "motivo", motivo));
        erros.putIfAbsent(campo, motivo);
    }

    private ResultadoSprintResposta montarResultado(Sprint sprint, List<AlocacaoSprint> passagensVisiveis) {
        Map<Long, AlocacaoSprint> porId = new HashMap<>();
        Map<Long, AlocacaoSprint> destinoPorOrigemId = new HashMap<>();
        Map<Long, SprintResumo> sprintOrigemPorAtividade = new HashMap<>();
        Map<Long, OffsetDateTime> ultimaReaberturaPorAtividade = new HashMap<>();

        if (!passagensVisiveis.isEmpty()) {
            List<Long> passagemIds = passagensVisiveis.stream().map(AlocacaoSprint::getId).toList();
            alocacoes.listarPorTransferidasDe(passagemIds)
                    .forEach(filha -> destinoPorOrigemId.putIfAbsent(filha.getTransferidaDaAlocacaoId(), filha));

            Set<Long> atividadeIds = passagensVisiveis.stream()
                    .map(al -> al.getAtividade().getId())
                    .collect(Collectors.toCollection(LinkedHashSet::new));
            alocacoes.listarPorAtividades(atividadeIds).forEach(al -> {
                porId.put(al.getId(), al);
                sprintOrigemPorAtividade.putIfAbsent(al.getAtividade().getId(), SprintResumo.de(al.getSprint()));
            });
            historicoStatus.listarReaberturasPorAtividades(atividadeIds, EstadoAtividade.CONCLUIDA)
                    .forEach(h -> ultimaReaberturaPorAtividade.merge(
                            h.getAtividade().getId(), h.getAlteradoEm(), (a, b) -> a.isAfter(b) ? a : b));
        }

        List<ItemResultadoPassagem> concluidas = new ArrayList<>();
        List<ItemResultadoPassagem> naoConcluidas = new ArrayList<>();
        List<ItemResultadoRetirada> retiradas = new ArrayList<>();
        List<ItemResultadoPassagem> emAberto = new ArrayList<>();

        for (AlocacaoSprint passagem : passagensVisiveis) {
            Atividade atividade = passagem.getAtividade();
            SprintResumo sprintOrigem = sprintOrigemPorAtividade.getOrDefault(
                    atividade.getId(), SprintResumo.de(passagem.getSprint()));
            Resumo transferidaPor = MapeadoresAtividades.transferidaPorDaPassagem(passagem, porId);
            String motivoEntrada = MapeadoresAtividades.motivoEntradaDaPassagem(passagem, porId);
            DesfechoAlocacao desfecho = passagem.getDesfecho();

            switch (desfecho) {
                case CONCLUIDA -> {
                    OffsetDateTime ultimaReabertura = ultimaReaberturaPorAtividade.get(atividade.getId());
                    boolean reaberta = atividade.getStatus() != EstadoAtividade.CONCLUIDA
                            || (ultimaReabertura != null && passagem.getSaidaEm() != null
                                    && ultimaReabertura.isAfter(passagem.getSaidaEm()));
                    concluidas.add(new ItemResultadoPassagem(
                            passagem.getId(), atividade.getId(), atividade.getTitulo(), passagem.getOrigem(),
                            passagem.getTransferidaDaAlocacaoId(), sprintOrigem, transferidaPor, motivoEntrada,
                            desfecho, passagem.getEstadoNoEncerramento(), atividade.getStatus(), reaberta,
                            atividade.getPrazo(), passagem.getEntradaEm(), passagem.getSaidaEm(), null));
                }
                case NAO_CONCLUIDA -> naoConcluidas.add(new ItemResultadoPassagem(
                        passagem.getId(), atividade.getId(), atividade.getTitulo(), passagem.getOrigem(),
                        passagem.getTransferidaDaAlocacaoId(), sprintOrigem, transferidaPor, motivoEntrada,
                        desfecho, passagem.getEstadoNoEncerramento(), atividade.getStatus(), false,
                        atividade.getPrazo(), passagem.getEntradaEm(), passagem.getSaidaEm(),
                        resolverDestino(destinoPorOrigemId.get(passagem.getId()))));
                case RETIRADA -> retiradas.add(new ItemResultadoRetirada(
                        passagem.getId(), atividade.getId(), atividade.getTitulo(), passagem.getOrigem(),
                        passagem.getTransferidaDaAlocacaoId(), sprintOrigem, transferidaPor, motivoEntrada,
                        desfecho, passagem.getEstadoNoEncerramento(), atividade.getStatus(), false,
                        atividade.getPrazo(), passagem.getEntradaEm(), passagem.getSaidaEm(),
                        Resumo.de(passagem.getEncerradaPor()), passagem.getMotivoTransferencia(),
                        resolverDestino(destinoPorOrigemId.get(passagem.getId()))));
                case ALOCADA -> emAberto.add(new ItemResultadoPassagem(
                        passagem.getId(), atividade.getId(), atividade.getTitulo(), passagem.getOrigem(),
                        passagem.getTransferidaDaAlocacaoId(), sprintOrigem, transferidaPor, motivoEntrada,
                        desfecho, passagem.getEstadoNoEncerramento(), atividade.getStatus(), false,
                        atividade.getPrazo(), passagem.getEntradaEm(), passagem.getSaidaEm(), null));
            }
        }

        return new ResultadoSprintResposta(
                new CabecalhoSprintResultado(
                        sprint.getId(), sprint.getNome(), sprint.getInicio(), sprint.getFim(),
                        sprint.getIniciadaEm(), sprint.getEncerradaEm(), Resumo.de(sprint.getEncerradaPor()),
                        sprint.getSituacao()),
                new ResumoResultadoSprint(
                        passagensVisiveis.size(), concluidas.size(), naoConcluidas.size(),
                        retiradas.size(), emAberto.size()),
                concluidas, naoConcluidas, retiradas, emAberto);
    }

    private static DestinoPassagemResumo resolverDestino(AlocacaoSprint filha) {
        return filha == null
                ? new DestinoPassagemResumo(TipoDestinoAlocacao.BACKLOG, null)
                : new DestinoPassagemResumo(TipoDestinoAlocacao.SPRINT, SprintResumo.de(filha.getSprint()));
    }

    private Usuario exigirGestaoDeSprints(Long atorId) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        if (!PoliticaAtividades.podeGerenciarSprints(ator)) {
            throw new AcessoNegadoException("Apenas Capitão e Gestores podem gerenciar Sprints e Alocações.");
        }
        return ator;
    }

    private static void validarPeriodo(LocalDate inicio, LocalDate fim) {
        if (fim.isBefore(inicio)) {
            throw new RegraDeNegocioException(
                    "A data final prevista não pode ser anterior à data de início.",
                    Map.of("erros", Map.of("fim", "Informe uma data igual ou posterior ao início da Sprint.")));
        }
    }

    private static List<RequisitoAlocacaoPendente> requisitosPendentes(Atividade atividade, LocalDate prazoEfetivo) {
        List<RequisitoAlocacaoPendente> faltantes = new ArrayList<>();
        if (prazoEfetivo == null) {
            faltantes.add(RequisitoAlocacaoPendente.PRAZO);
        }
        if (!EstimativaFibonacci.ehValida(atividade.getEstimativaFibonacci())) {
            faltantes.add(RequisitoAlocacaoPendente.ESTIMATIVA);
        }
        if (!atividade.temResponsavelAtivo()) {
            faltantes.add(RequisitoAlocacaoPendente.RESPONSAVEL_ATIVO);
        }
        return faltantes;
    }

    private static void validarRequisitosDeAlocacao(Atividade atividade) {
        List<RequisitoAlocacaoPendente> faltantes = requisitosPendentes(atividade, atividade.getPrazo());
        if (faltantes.isEmpty()) {
            return;
        }
        Map<String, String> erros = new LinkedHashMap<>();
        for (RequisitoAlocacaoPendente req : faltantes) {
            switch (req) {
                case PRAZO -> erros.put("prazo", "Defina um prazo antes de alocar a Atividade em uma Sprint.");
                case ESTIMATIVA -> erros.put("estimativaFibonacci",
                        "Defina uma Estimativa Fibonacci válida (1, 2, 3, 5, 8, 13 ou 21) antes de alocar.");
                case RESPONSAVEL_ATIVO ->
                    erros.put("responsavelIds", "Atribua pelo menos um Responsável ativo antes de alocar.");
            }
        }
        throw new RegraDeNegocioException(
                "A Atividade não atende aos requisitos mínimos para alocação em Sprint.",
                Map.of("requisitosFaltantes", List.copyOf(faltantes), "erros", erros));
    }

    /** Resumo da Sprint exibida no Quadro; {@code passagensVisiveis} já vêm filtradas ao escopo do ator. */
    @Transactional(readOnly = true)
    public SprintResumoDetalhadoResposta resumoParaQuadro(Usuario ator, Sprint sprint,
            List<AlocacaoSprint> passagensVisiveis) {
        Sprint emAndamento = sprints.findFirstByIniciadaEmIsNotNullAndEncerradaEmIsNull().orElse(null);
        return resumoDetalhado(ator, sprint, passagensVisiveis, emAndamento);
    }

    private SprintResumoDetalhadoResposta resumoDetalhado(Usuario ator, Sprint sprint,
            List<AlocacaoSprint> passagensVisiveis, Sprint emAndamento) {
        return new SprintResumoDetalhadoResposta(
                sprint.getId(),
                sprint.getNome(),
                sprint.getObjetivo(),
                sprint.getInicio(),
                sprint.getFim(),
                sprint.getIniciadaEm(),
                sprint.getEncerradaEm(),
                sprint.getSituacao(),
                Resumo.de(sprint.getCriadaPor()),
                Resumo.de(sprint.getIniciadaPor()),
                Resumo.de(sprint.getEncerradaPor()),
                resumoPassagens(passagensVisiveis),
                alertas(sprint),
                capacidades(ator, sprint, emAndamento));
    }

    private static ResumoPassagensSprint resumoPassagens(List<AlocacaoSprint> passagens) {
        int emAberto = 0;
        int concluidas = 0;
        int naoConcluidas = 0;
        int retiradas = 0;
        for (AlocacaoSprint passagem : passagens) {
            switch (passagem.getDesfecho()) {
                case ALOCADA -> emAberto++;
                case CONCLUIDA -> concluidas++;
                case NAO_CONCLUIDA -> naoConcluidas++;
                case RETIRADA -> retiradas++;
            }
        }
        return new ResumoPassagensSprint(passagens.size(), emAberto, concluidas, naoConcluidas, retiradas);
    }

    private AlertasSprintResumo alertas(Sprint sprint) {
        return AlertasAtividades.daSprint(sprint, CalendarioConfig.hoje(relogio));
    }

    private static CapacidadesSprintResposta capacidades(Usuario ator, Sprint sprint, Sprint emAndamento) {
        boolean gestor = PoliticaAtividades.podeGerenciarSprints(ator);
        SituacaoSprint situacao = sprint.getSituacao();
        boolean podeEditar = gestor && situacao != SituacaoSprint.ENCERRADA;
        boolean outraAtiva = emAndamento != null && !emAndamento.getId().equals(sprint.getId());
        boolean podeIniciar = gestor && situacao == SituacaoSprint.PLANEJADA && !outraAtiva;
        String motivoBloqueioInicio = gestor && situacao == SituacaoSprint.PLANEJADA && outraAtiva
                ? "Já existe uma Sprint em andamento (" + emAndamento.getNome() + ")."
                : null;
        boolean podeAlocar = gestor && situacao != SituacaoSprint.ENCERRADA;
        boolean podeEncerrar = gestor && situacao == SituacaoSprint.EM_ANDAMENTO;
        return new CapacidadesSprintResposta(podeEditar, podeIniciar, motivoBloqueioInicio, podeAlocar, podeEncerrar);
    }

    private static PassagemSprintResposta passagemResposta(AlocacaoSprint passagem) {
        Atividade atividade = passagem.getAtividade();
        return new PassagemSprintResposta(
                passagem.getId(),
                atividade.getId(),
                atividade.getTitulo(),
                atividade.getPrioridade(),
                atividade.getEstimativaFibonacci(),
                atividade.getPrazo(),
                atividade.isCompartilhada(),
                MapeadoresAtividades.subsistemasOrdenados(atividade),
                MapeadoresAtividades.responsaveisOrdenados(atividade),
                passagem.getOrigem(),
                passagem.getDesfecho(),
                passagem.getEstadoNoEncerramento(),
                atividade.getStatus(),
                passagem.isRetiradaAntesEncerramento(),
                passagem.getEntradaEm(),
                passagem.getSaidaEm());
    }

    private static boolean causouRestricao(Throwable erro, String indice) {
        for (Throwable atual = erro; atual != null; atual = atual.getCause()) {
            String mensagem = atual.getMessage();
            if (mensagem != null && mensagem.contains(indice)) {
                return true;
            }
        }
        return false;
    }
}
