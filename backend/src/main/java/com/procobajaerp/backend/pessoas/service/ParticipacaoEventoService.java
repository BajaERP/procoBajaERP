package com.procobajaerp.backend.pessoas.service;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.json.JsonMapper;

import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.equipe.domain.Usuario;
import com.procobajaerp.backend.equipe.service.CatalogoEquipeService;
import com.procobajaerp.backend.pessoas.domain.HistoricoParticipacaoEvento;
import com.procobajaerp.backend.pessoas.domain.ParticipacaoEvento;
import com.procobajaerp.backend.pessoas.domain.PoliticaPessoas;
import com.procobajaerp.backend.pessoas.domain.SituacaoParticipacao;
import com.procobajaerp.backend.pessoas.dto.AtualizarPrevistasRequisicao;
import com.procobajaerp.backend.pessoas.dto.CorrigirParticipacaoValidadaRequisicao;
import com.procobajaerp.backend.pessoas.dto.ItemHistoricoParticipacaoResposta;
import com.procobajaerp.backend.pessoas.dto.ParticipacaoEventoResposta;
import com.procobajaerp.backend.pessoas.dto.ParticipacoesEventoResposta;
import com.procobajaerp.backend.pessoas.dto.ParticipacoesEventoResposta.CapacidadesParticipacaoEvento;
import com.procobajaerp.backend.pessoas.dto.ParticipacoesEventoResposta.EventoResumo;
import com.procobajaerp.backend.pessoas.dto.RegistrarChamadaEventoRequisicao;
import com.procobajaerp.backend.pessoas.dto.RegistrarChamadaEventoRequisicao.ItemChamadaEventoRequisicao;
import com.procobajaerp.backend.pessoas.dto.ValidarPresencasRequisicao;
import com.procobajaerp.backend.pessoas.repository.HistoricoParticipacaoEventoRepository;
import com.procobajaerp.backend.pessoas.repository.ParticipacaoEventoRepository;
import com.procobajaerp.backend.pessoas.service.ContextoEventoLeituraService.EventoContexto;
import com.procobajaerp.backend.shared.AcessoNegadoException;
import com.procobajaerp.backend.shared.ConflitoException;
import com.procobajaerp.backend.shared.NaoEncontradoException;
import com.procobajaerp.backend.shared.RegraDeNegocioException;

@Service
@Transactional
public class ParticipacaoEventoService {

    private final ParticipacaoEventoRepository participacoes;
    private final HistoricoParticipacaoEventoRepository historicos;
    private final ContextoEventoLeituraService contextoEventos;
    private final CatalogoEquipeService equipe;
    private final JsonMapper json;

    public ParticipacaoEventoService(ParticipacaoEventoRepository participacoes,
            HistoricoParticipacaoEventoRepository historicos,
            ContextoEventoLeituraService contextoEventos,
            CatalogoEquipeService equipe,
            JsonMapper json) {
        this.participacoes = participacoes;
        this.historicos = historicos;
        this.contextoEventos = contextoEventos;
        this.equipe = equipe;
        this.json = json;
    }

    @Transactional(readOnly = true)
    public ParticipacoesEventoResposta listar(Long atorId, Long eventoId) {
        Usuario ator = buscarAtorPermitido(atorId);
        EventoContexto evento = buscarEventoExistente(eventoId);
        Map<Long, Usuario> ativosPorId = mapearAtivosPorId();
        AutoridadeChamada autoridade = resolverAutoridade(ator, evento, ativosPorId);

        boolean admin = PoliticaPessoas.administraPessoas(ator);
        List<ParticipacaoEventoResposta> lista = participacoes.listarDoEvento(eventoId).stream()
                .filter(p -> podeConsultarParticipacao(ator, admin, autoridade, p))
                .map(ParticipacaoEventoResposta::de)
                .toList();

        boolean podeGerenciarPrevistas = !evento.isCancelado()
                && autoridade.temResponsavelChamada()
                && autoridade.podeOperar();
        boolean podeLancarChamadaFinal = podeGerenciarPrevistas
                && !OffsetDateTime.now().isBefore(evento.inicioEm());

        return new ParticipacoesEventoResposta(
                new EventoResumo(
                        evento.id(),
                        evento.tipo(),
                        evento.nome(),
                        evento.inicioEm(),
                        evento.isCancelado(),
                        evento.semanal(),
                        evento.dosGestores()),
                new CapacidadesParticipacaoEvento(
                        podeGerenciarPrevistas,
                        podeLancarChamadaFinal,
                        !evento.isCancelado() && admin,
                        !evento.isCancelado() && admin),
                calcularSugestoes(ator, evento, autoridade, ativosPorId),
                lista);
    }

    @Transactional(readOnly = true)
    public List<ItemHistoricoParticipacaoResposta> listarHistorico(Long atorId, Long eventoId, Long participacaoId) {
        Usuario ator = buscarAtorPermitido(atorId);
        EventoContexto evento = buscarEventoExistente(eventoId);
        ParticipacaoEvento participacao = participacoes.buscarCompleta(participacaoId)
                .filter(p -> p.getEventoId().equals(eventoId))
                .orElseThrow(() -> new NaoEncontradoException("Participação em Evento não encontrada."));

        AutoridadeChamada autoridade = resolverAutoridade(ator, evento, mapearAtivosPorId());
        if (!podeConsultarParticipacao(ator, PoliticaPessoas.administraPessoas(ator), autoridade, participacao)) {
            throw new AcessoNegadoException("Você não possui acesso ao histórico desta Participação.");
        }
        return historicos.listarDaParticipacao(participacaoId).stream()
                .map(ItemHistoricoParticipacaoResposta::de)
                .toList();
    }

    public List<ParticipacaoEventoResposta> atualizarPrevistas(Long atorId, Long eventoId,
            AtualizarPrevistasRequisicao dados) {
        Usuario ator = buscarAtorPermitido(atorId);
        EventoContexto evento = buscarEventoExistente(eventoId);
        if (evento.isCancelado()) {
            throw new ConflitoException(
                    "Não é possível alterar lista Prevista de um Evento cancelado.",
                    Map.of("codigo", "EVENTO_CANCELADO"));
        }

        Map<Long, Usuario> ativosPorId = mapearAtivosPorId();
        AutoridadeChamada autoridade = resolverAutoridade(ator, evento, ativosPorId);
        if (!autoridade.temResponsavelChamada()) {
            if (ator.getPerfil() == Perfil.MEMBRO) {
                throw new AcessoNegadoException("Membro não gerencia lista Prevista de Evento.");
            }
            throw new RegraDeNegocioException(
                    "Defina um responsável ativo pela chamada antes de preparar a lista Prevista.",
                    Map.of("codigo", "SEM_RESPONSAVEL_CHAMADA"));
        }
        if (!autoridade.podeOperar()) {
            throw new AcessoNegadoException("Você não é responsável pela chamada deste Evento.");
        }

        Set<Long> desejados = new LinkedHashSet<>();
        if (Boolean.TRUE.equals(dados != null ? dados.usarSugestao() : null)) {
            desejados.addAll(calcularSugestoes(ator, evento, autoridade, ativosPorId));
        }
        if (dados != null && dados.usuarioIds() != null) {
            for (Long uid : dados.usuarioIds()) {
                Usuario alvo = ativosPorId.get(uid);
                if (alvo == null || alvo.getPerfil() == Perfil.ORIENTADOR) {
                    throw new RegraDeNegocioException(
                            "Um dos integrantes selecionados não está ativo na equipe.",
                            Map.of("codigo", "PARTICIPANTE_INVALIDO", "usuarioId", uid));
                }
                if (autoridade.escopoSubsistemaId() != null && (alvo.getSubsistema() == null
                        || !alvo.getSubsistema().getId().equals(autoridade.escopoSubsistemaId()))) {
                    throw new AcessoNegadoException(
                            "Em Reunião semanal, o Líder seleciona apenas integrantes do próprio Subsistema.");
                }
                desejados.add(uid);
            }
        }

        List<ParticipacaoEvento> atuais = participacoes.listarDoEvento(eventoId);
        Map<Long, ParticipacaoEvento> atuaisPorUsuario = new HashMap<>();
        for (ParticipacaoEvento p : atuais) {
            atuaisPorUsuario.put(p.getUsuario().getId(), p);
        }

        OffsetDateTime agora = OffsetDateTime.now();
        for (Long uid : desejados) {
            if (!atuaisPorUsuario.containsKey(uid)) {
                ParticipacaoEvento prevista = new ParticipacaoEvento(
                        eventoId, ativosPorId.get(uid), SituacaoParticipacao.PREVISTA, null, ator, agora);
                participacoes.saveAndFlush(prevista);
                historicos.saveAndFlush(new HistoricoParticipacaoEvento(
                        prevista.getId(), ator, "PREVISTA_REGISTRADA", null, snapshotJson(prevista), null, agora));
            }
        }

        return participacoes.listarDoEvento(eventoId).stream()
                .filter(p -> podeConsultarParticipacao(ator, PoliticaPessoas.administraPessoas(ator), autoridade, p))
                .map(ParticipacaoEventoResposta::de)
                .toList();
    }

    public List<ParticipacaoEventoResposta> registrarChamada(Long atorId, Long eventoId,
            RegistrarChamadaEventoRequisicao dados) {
        Usuario ator = buscarAtorPermitido(atorId);
        EventoContexto evento = buscarEventoExistente(eventoId);
        if (evento.isCancelado()) {
            throw new ConflitoException(
                    "Não é possível lançar chamada em Evento cancelado.",
                    Map.of("codigo", "EVENTO_CANCELADO"));
        }

        Map<Long, Usuario> ativosPorId = mapearAtivosPorId();
        AutoridadeChamada autoridade = resolverAutoridade(ator, evento, ativosPorId);
        if (!autoridade.temResponsavelChamada()) {
            if (ator.getPerfil() == Perfil.MEMBRO) {
                throw new AcessoNegadoException("Membro não possui permissão para lançar chamada de Evento.");
            }
            throw new RegraDeNegocioException(
                    "Este Evento não possui responsável ativo atribuído para chamada.",
                    Map.of("codigo", "SEM_RESPONSAVEL_CHAMADA"));
        }
        if (!autoridade.podeOperar()) {
            throw new AcessoNegadoException("Você não possui permissão para lançar chamada neste Evento.");
        }

        OffsetDateTime agora = OffsetDateTime.now();
        if (agora.isBefore(evento.inicioEm())) {
            throw new RegraDeNegocioException(
                    "Não é permitido lançar chamada final antes do início do Evento.",
                    Map.of("codigo", "EVENTO_NAO_INICIADO"));
        }

        List<ParticipacaoEvento> existentes = participacoes.listarDoEvento(eventoId);
        Map<Long, ParticipacaoEvento> existentesPorUsuario = existentes.stream()
                .collect(Collectors.toMap(p -> p.getUsuario().getId(), Function.identity()));
        List<Long> idsParaTravar = existentes.stream().map(ParticipacaoEvento::getId).sorted().toList();
        for (Long pid : idsParaTravar) {
            participacoes.travar(pid);
        }

        List<Map<String, Object>> erros = new ArrayList<>();
        Set<Long> vistos = new HashSet<>();
        List<ItemChamadaProcessado> processados = new ArrayList<>();

        for (int i = 0; i < dados.itens().size(); i++) {
            ItemChamadaEventoRequisicao item = dados.itens().get(i);
            if (!vistos.add(item.usuarioId())) {
                erros.add(erroItem(i, item.usuarioId(), "PARTICIPANTE_DUPLICADO",
                        "Este integrante foi informado mais de uma vez nesta chamada."));
                continue;
            }
            if (item.situacao() == SituacaoParticipacao.PREVISTA) {
                erros.add(erroItem(i, item.usuarioId(), "SITUACAO_FINAL_OBRIGATORIA",
                        "A chamada final exige PRESENTE, AUSENTE ou JUSTIFICADA."));
                continue;
            }
            String justificativa = normalizar(item.justificativa());
            if (item.situacao() == SituacaoParticipacao.JUSTIFICADA && justificativa == null) {
                erros.add(erroItem(i, item.usuarioId(), "JUSTIFICATIVA_OBRIGATORIA",
                        "Informe o motivo para Participação Justificada."));
                continue;
            }
            if (item.situacao() != SituacaoParticipacao.JUSTIFICADA) {
                justificativa = null;
            }

            Usuario alvo = ativosPorId.get(item.usuarioId());
            if (alvo == null || alvo.getPerfil() == Perfil.ORIENTADOR) {
                erros.add(erroItem(i, item.usuarioId(), "PARTICIPANTE_INVALIDO",
                        "Integrante não encontrado ou inelegível para chamada."));
                continue;
            }
            if (autoridade.escopoSubsistemaId() != null && (alvo.getSubsistema() == null
                    || !alvo.getSubsistema().getId().equals(autoridade.escopoSubsistemaId()))) {
                erros.add(erroItem(i, item.usuarioId(), "FORA_DO_ESCOPO",
                        "Integrante não pertence ao Subsistema autorizado nesta Reunião semanal."));
                continue;
            }

            ParticipacaoEvento existente = existentesPorUsuario.get(alvo.getId());
            if (existente != null && existente.isValidada()) {
                erros.add(erroItem(i, item.usuarioId(), "JA_VALIDADA",
                        "Participação já validada só pode ser corrigida por Capitão ou Gestor."));
                continue;
            }
            processados.add(new ItemChamadaProcessado(alvo, item.situacao(), justificativa, existente));
        }

        if (!erros.isEmpty()) {
            throw new RegraDeNegocioException(
                    "Nenhum lançamento da chamada foi gravado porque " + erros.size() + " item(ns) exigem ajuste.",
                    Map.of("codigo", "LOTE_CHAMADA_EVENTO_INVALIDO", "itensInvalidos", erros));
        }

        List<ParticipacaoEvento> salvos = new ArrayList<>();
        for (ItemChamadaProcessado item : processados) {
            if (item.existente() == null) {
                ParticipacaoEvento novo = new ParticipacaoEvento(
                        eventoId, item.alvo(), item.situacao(), item.justificativa(), ator, agora);
                participacoes.saveAndFlush(novo);
                historicos.saveAndFlush(new HistoricoParticipacaoEvento(
                        novo.getId(), ator, "CHAMADA_REGISTRADA", null, snapshotJson(novo), null, agora));
                salvos.add(novo);
            } else {
                String antes = snapshotJson(item.existente());
                item.existente().registrarChamada(item.situacao(), item.justificativa(), ator, agora);
                participacoes.flush();
                historicos.saveAndFlush(new HistoricoParticipacaoEvento(
                        item.existente().getId(), ator, "CHAMADA_ATUALIZADA", antes, snapshotJson(item.existente()),
                        null, agora));
                salvos.add(item.existente());
            }
        }
        return salvos.stream().map(ParticipacaoEventoResposta::de).toList();
    }

    public List<ParticipacaoEventoResposta> validarEmLote(Long atorId, Long eventoId, ValidarPresencasRequisicao dados) {
        Usuario ator = buscarAdmin(atorId, "Apenas Capitão ou Gestor pode validar Participações em Eventos.");
        EventoContexto evento = buscarEventoExistente(eventoId);
        if (evento.isCancelado()) {
            throw new ConflitoException(
                    "Não é possível validar Participações de um Evento cancelado.",
                    Map.of("codigo", "EVENTO_CANCELADO"));
        }

        List<Long> idsUnicos = List.copyOf(new LinkedHashSet<>(dados.ids()));
        for (Long pid : idsUnicos.stream().sorted().toList()) {
            participacoes.travar(pid);
        }

        List<Map<String, Object>> erros = new ArrayList<>();
        List<ParticipacaoEvento> alvos = new ArrayList<>(idsUnicos.size());

        for (int i = 0; i < idsUnicos.size(); i++) {
            Long pid = idsUnicos.get(i);
            ParticipacaoEvento p = participacoes.buscarCompleta(pid)
                    .filter(reg -> reg.getEventoId().equals(eventoId))
                    .orElse(null);
            if (p == null) {
                erros.add(erroValidacao(i, pid, "REGISTRO_NAO_ENCONTRADO", "Participação não encontrada no Evento."));
                continue;
            }
            if (p.isPrevista()) {
                erros.add(erroValidacao(i, pid, "PARTICIPACAO_PREVISTA_NAO_VALIDAVEL",
                        "Participação Prevista permanece fora da fila e dos indicadores até chamada final."));
                continue;
            }
            if (p.isValidada()) {
                erros.add(erroValidacao(i, pid, "JA_VALIDADA", "Participação já validada."));
                continue;
            }
            alvos.add(p);
        }

        if (!erros.isEmpty()) {
            throw new RegraDeNegocioException(
                    "Nenhuma Participação do lote foi validada porque " + erros.size() + " item(ns) estão inválidos.",
                    Map.of("codigo", "LOTE_VALIDACAO_INVALIDO", "itensInvalidos", erros));
        }

        String observacao = normalizar(dados.observacao());
        OffsetDateTime agora = OffsetDateTime.now();
        for (ParticipacaoEvento p : alvos) {
            String antes = snapshotJson(p);
            p.validar(ator, agora);
            participacoes.flush();
            historicos.saveAndFlush(new HistoricoParticipacaoEvento(
                    p.getId(), ator, "VALIDADA", antes, snapshotJson(p), observacao, agora));
        }
        return alvos.stream().map(ParticipacaoEventoResposta::de).toList();
    }

    public ParticipacaoEventoResposta corrigirPosValidacao(Long atorId, Long eventoId, Long participacaoId,
            CorrigirParticipacaoValidadaRequisicao dados) {
        Usuario ator = buscarAdmin(atorId, "Apenas Capitão ou Gestor pode corrigir Participação validada.");
        EventoContexto evento = buscarEventoExistente(eventoId);
        if (evento.isCancelado()) {
            throw new ConflitoException(
                    "Não é possível corrigir Participação de um Evento cancelado.",
                    Map.of("codigo", "EVENTO_CANCELADO"));
        }

        participacoes.travar(participacaoId)
                .filter(p -> p.getEventoId().equals(eventoId))
                .orElseThrow(() -> new NaoEncontradoException("Participação em Evento não encontrada."));
        ParticipacaoEvento participacao = participacoes.buscarCompleta(participacaoId)
                .filter(p -> p.getEventoId().equals(eventoId))
                .orElseThrow(() -> new NaoEncontradoException("Participação em Evento não encontrada."));

        if (!participacao.isValidada()) {
            throw new ConflitoException(
                    "Esta Participação ainda não foi validada; corrija pela chamada normal.",
                    Map.of("codigo", "NAO_VALIDADA"));
        }
        if (dados.situacao() == SituacaoParticipacao.PREVISTA) {
            throw new RegraDeNegocioException(
                    "A correção pós-Validação exige situação final (PRESENTE, AUSENTE ou JUSTIFICADA).",
                    Map.of("codigo", "SITUACAO_FINAL_OBRIGATORIA"));
        }
        String justificativa = normalizar(dados.justificativa());
        if (dados.situacao() == SituacaoParticipacao.JUSTIFICADA && justificativa == null) {
            throw new RegraDeNegocioException(
                    "Informe a justificativa para Participação Justificada.",
                    Map.of("codigo", "JUSTIFICATIVA_OBRIGATORIA"));
        }
        if (dados.situacao() != SituacaoParticipacao.JUSTIFICADA) {
            justificativa = null;
        }

        String antes = snapshotJson(participacao);
        String motivo = dados.motivo().strip();
        OffsetDateTime agora = OffsetDateTime.now();
        participacao.corrigirPosValidacao(dados.situacao(), justificativa);
        participacoes.flush();
        historicos.saveAndFlush(new HistoricoParticipacaoEvento(
                participacao.getId(), ator, "CORRIGIDA_POS_VALIDACAO", antes, snapshotJson(participacao),
                motivo, agora));
        return ParticipacaoEventoResposta.de(participacao);
    }

    private Usuario buscarAtorPermitido(Long atorId) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        if (!ator.isAtivo() || ator.getPerfil() == Perfil.ORIENTADOR) {
            throw new AcessoNegadoException("Você não possui acesso à Participação em Eventos.");
        }
        return ator;
    }

    private Usuario buscarAdmin(Long atorId, String mensagem) {
        Usuario ator = buscarAtorPermitido(atorId);
        if (!PoliticaPessoas.administraPessoas(ator)) {
            throw new AcessoNegadoException(mensagem);
        }
        return ator;
    }

    private EventoContexto buscarEventoExistente(Long eventoId) {
        return contextoEventos.buscarEvento(eventoId)
                .orElseThrow(() -> new NaoEncontradoException("Evento não encontrado."));
    }

    private Map<Long, Usuario> mapearAtivosPorId() {
        return equipe.listarUsuariosCompletos().stream()
                .filter(Usuario::isAtivo)
                .collect(Collectors.toMap(Usuario::getId, Function.identity()));
    }

    private static AutoridadeChamada resolverAutoridade(Usuario ator, EventoContexto ev,
            Map<Long, Usuario> ativosPorId) {
        if (ev.isReuniao() && ev.semanal()) {
            if (PoliticaPessoas.administraPessoas(ator)) {
                return new AutoridadeChamada(true, true, null);
            }
            if (ator.getPerfil() == Perfil.LIDER
                    && ator.getSubsistema() != null
                    && ator.getSubsistema().isAtivo()
                    && ev.subsistemasReuniaoIds().contains(ator.getSubsistema().getId())) {
                return new AutoridadeChamada(true, true, ator.getSubsistema().getId());
            }
            return new AutoridadeChamada(true, false, null);
        }

        if (ev.isReuniao() && ev.dosGestores()) {
            Set<Long> gestoresResponsaveis = new LinkedHashSet<>();
            for (Long uid : ev.responsaveisChamadaIds()) {
                Usuario u = ativosPorId.get(uid);
                if (u != null && u.getPerfil() == Perfil.GESTOR) {
                    gestoresResponsaveis.add(uid);
                }
            }
            if (gestoresResponsaveis.isEmpty() && ev.responsavelPrincipalUsuarioId() != null) {
                Usuario principal = ativosPorId.get(ev.responsavelPrincipalUsuarioId());
                if (principal != null && principal.getPerfil() == Perfil.GESTOR) {
                    gestoresResponsaveis.add(principal.getId());
                }
            }
            boolean temResp = !gestoresResponsaveis.isEmpty();
            boolean podeOperar = temResp && gestoresResponsaveis.contains(ator.getId());
            return new AutoridadeChamada(temResp, podeOperar, null);
        }

        // Competições, Eventos gerais e Reuniões avulsas exigem atribuição explícita com registra_participacao = true.
        Set<Long> responsaveisValidos = new LinkedHashSet<>();
        for (Long uid : ev.responsaveisChamadaIds()) {
            Usuario u = ativosPorId.get(uid);
            if (u != null && (u.getPerfil().administraEquipe() || u.getPerfil() == Perfil.LIDER)) {
                responsaveisValidos.add(uid);
            }
        }
        boolean temResp = !responsaveisValidos.isEmpty();
        boolean podeOperar = temResp && responsaveisValidos.contains(ator.getId());
        return new AutoridadeChamada(temResp, podeOperar, null);
    }

    private static boolean podeConsultarParticipacao(Usuario ator, boolean admin, AutoridadeChamada autoridade,
            ParticipacaoEvento p) {
        if (admin) {
            return true;
        }
        if (p.getUsuario().getId().equals(ator.getId())) {
            return true;
        }
        if (!autoridade.podeOperar()) {
            return false;
        }
        if (autoridade.escopoSubsistemaId() != null) {
            return p.getUsuario().getSubsistema() != null
                    && p.getUsuario().getSubsistema().getId().equals(autoridade.escopoSubsistemaId());
        }
        return true;
    }

    private static List<Long> calcularSugestoes(Usuario ator, EventoContexto ev, AutoridadeChamada autoridade,
            Map<Long, Usuario> ativosPorId) {
        if (!autoridade.podeOperar()) {
            return List.of();
        }
        if (ev.isReuniao() && ev.semanal()) {
            return ativosPorId.values().stream()
                    .filter(u -> u.getPerfil() != Perfil.ORIENTADOR)
                    .filter(u -> u.getSubsistema() != null
                            && ev.subsistemasReuniaoIds().contains(u.getSubsistema().getId()))
                    .filter(u -> autoridade.escopoSubsistemaId() == null
                            || u.getSubsistema().getId().equals(autoridade.escopoSubsistemaId()))
                    .map(Usuario::getId)
                    .sorted()
                    .toList();
        }
        if (ev.isReuniao() && ev.dosGestores()) {
            return ativosPorId.values().stream()
                    .filter(u -> u.getPerfil() == Perfil.GESTOR)
                    .map(Usuario::getId)
                    .sorted()
                    .toList();
        }
        if (ev.isCompeticao()) {
            return ev.inscritosConfirmadosIds().stream()
                    .filter(ativosPorId::containsKey)
                    .sorted()
                    .toList();
        }
        return List.of();
    }

    private String snapshotJson(ParticipacaoEvento p) {
        Map<String, Object> mapa = new LinkedHashMap<>();
        mapa.put("situacao", p.getSituacao().name());
        mapa.put("justificativa", p.getJustificativa());
        mapa.put("registradaPorId", p.getRegistradaPor().getId());
        mapa.put("validadoPorId", p.getValidadoPor() == null ? null : p.getValidadoPor().getId());
        mapa.put("validadoEm", p.getValidadoEm() == null ? null : p.getValidadoEm().toString());
        return json.writeValueAsString(mapa);
    }

    private static Map<String, Object> erroItem(int indice, Long usuarioId, String codigo, String mensagem) {
        Map<String, Object> erro = new LinkedHashMap<>();
        erro.put("indice", indice);
        erro.put("usuarioId", usuarioId);
        erro.put("codigo", codigo);
        erro.put("mensagem", mensagem);
        return erro;
    }

    private static Map<String, Object> erroValidacao(int indice, Long registroId, String codigo, String mensagem) {
        Map<String, Object> erro = new LinkedHashMap<>();
        erro.put("indice", indice);
        erro.put("registroId", registroId);
        erro.put("codigo", codigo);
        erro.put("mensagem", mensagem);
        return erro;
    }

    private static String normalizar(String texto) {
        if (texto == null) {
            return null;
        }
        String limpo = texto.strip();
        return limpo.isEmpty() ? null : limpo;
    }

    private record AutoridadeChamada(boolean temResponsavelChamada, boolean podeOperar, Long escopoSubsistemaId) {
    }

    private record ItemChamadaProcessado(Usuario alvo, SituacaoParticipacao situacao, String justificativa,
            ParticipacaoEvento existente) {
    }
}
