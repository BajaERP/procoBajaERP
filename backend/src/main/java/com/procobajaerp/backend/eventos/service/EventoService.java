package com.procobajaerp.backend.eventos.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.equipe.domain.Subsistema;
import com.procobajaerp.backend.equipe.domain.Usuario;
import com.procobajaerp.backend.equipe.repository.SubsistemaRepository;
import com.procobajaerp.backend.equipe.repository.UsuarioRepository;
import com.procobajaerp.backend.eventos.domain.CompeticaoDetalhe;
import com.procobajaerp.backend.eventos.domain.Evento;
import com.procobajaerp.backend.eventos.domain.EventoResponsavel;
import com.procobajaerp.backend.eventos.domain.HistoricoRemarcacaoEvento;
import com.procobajaerp.backend.eventos.domain.PoliticaEventos;
import com.procobajaerp.backend.eventos.domain.ReuniaoDetalhe;
import com.procobajaerp.backend.eventos.domain.SituacaoChamadaEvento;
import com.procobajaerp.backend.eventos.domain.SituacaoEvento;
import com.procobajaerp.backend.eventos.domain.StatusInscricaoCompeticao;
import com.procobajaerp.backend.eventos.domain.TipoEvento;
import com.procobajaerp.backend.eventos.domain.TipoLogistica;
import com.procobajaerp.backend.eventos.dto.AgendaEventosResposta;
import com.procobajaerp.backend.eventos.dto.CancelarEventoRequisicao;
import com.procobajaerp.backend.eventos.dto.CapacidadesEventoResposta;
import com.procobajaerp.backend.eventos.dto.CapacidadesModuloEventosResposta;
import com.procobajaerp.backend.eventos.dto.CompeticaoEventoRequisicao;
import com.procobajaerp.backend.eventos.dto.CompeticaoEventoResposta;
import com.procobajaerp.backend.eventos.dto.DelegarResponsaveisLogisticaRequisicao;
import com.procobajaerp.backend.eventos.dto.DesignarResponsaveisChamadaRequisicao;
import com.procobajaerp.backend.eventos.dto.EventoDetalheResposta;
import com.procobajaerp.backend.eventos.dto.EventoResponsavelResposta;
import com.procobajaerp.backend.eventos.dto.EventoResumoResposta;
import com.procobajaerp.backend.eventos.dto.HistoricoRemarcacaoEventoResposta;
import com.procobajaerp.backend.eventos.dto.OpcoesEventosResposta;
import com.procobajaerp.backend.eventos.dto.RemarcarEventoRequisicao;
import com.procobajaerp.backend.eventos.dto.ReuniaoEventoRequisicao;
import com.procobajaerp.backend.eventos.dto.ReuniaoEventoResposta;
import com.procobajaerp.backend.eventos.dto.SalvarEventoRequisicao;
import com.procobajaerp.backend.eventos.repository.CompeticaoDetalheRepository;
import com.procobajaerp.backend.eventos.repository.EventoRepository;
import com.procobajaerp.backend.eventos.repository.EventoResponsavelRepository;
import com.procobajaerp.backend.eventos.repository.HistoricoRemarcacaoEventoRepository;
import com.procobajaerp.backend.eventos.repository.InscricaoCompeticaoRepository;
import com.procobajaerp.backend.eventos.repository.ReuniaoDetalheRepository;
import com.procobajaerp.backend.shared.AcessoNegadoException;
import com.procobajaerp.backend.shared.CalendarioConfig;
import com.procobajaerp.backend.shared.NaoEncontradoException;
import com.procobajaerp.backend.shared.RegraDeNegocioException;

@Service
public class EventoService {

    private final EventoRepository eventos;
    private final ReuniaoDetalheRepository reunioes;
    private final CompeticaoDetalheRepository competicoes;
    private final EventoResponsavelRepository responsaveis;
    private final HistoricoRemarcacaoEventoRepository remarcacoes;
    private final InscricaoCompeticaoRepository inscricoes;
    private final UsuarioRepository usuarios;
    private final SubsistemaRepository subsistemas;
    private final RelogioEventos relogio;
    private final ConsultaChamadaEventoAdapter chamadas;

    public EventoService(
            EventoRepository eventos,
            ReuniaoDetalheRepository reunioes,
            CompeticaoDetalheRepository competicoes,
            EventoResponsavelRepository responsaveis,
            HistoricoRemarcacaoEventoRepository remarcacoes,
            InscricaoCompeticaoRepository inscricoes,
            UsuarioRepository usuarios,
            SubsistemaRepository subsistemas,
            RelogioEventos relogio,
            ConsultaChamadaEventoAdapter chamadas) {
        this.eventos = eventos;
        this.reunioes = reunioes;
        this.competicoes = competicoes;
        this.responsaveis = responsaveis;
        this.remarcacoes = remarcacoes;
        this.inscricoes = inscricoes;
        this.usuarios = usuarios;
        this.subsistemas = subsistemas;
        this.relogio = relogio;
        this.chamadas = chamadas;
    }

    @Transactional(readOnly = true)
    public OpcoesEventosResposta opcoes(Long usuarioId) {
        Usuario ator = buscarAtor(usuarioId);
        List<OpcoesEventosResposta.SubsistemaResumo> subsistemasAtivos = subsistemas.findByAtivoTrueOrderByNomeAsc()
                .stream()
                .map(s -> new OpcoesEventosResposta.SubsistemaResumo(s.getId(), s.getNome(), s.isAtivo()))
                .toList();
        List<OpcoesEventosResposta.UsuarioResumo> membrosAtivos = usuarios.listarCompletos().stream()
                .filter(u -> u.isAtivo() && u.getPerfil() != Perfil.ORIENTADOR)
                .sorted(Comparator.comparing(Usuario::getNome, String.CASE_INSENSITIVE_ORDER).thenComparing(Usuario::getId))
                .map(EventoService::resumoUsuario)
                .toList();
        return new OpcoesEventosResposta(
                capacidadesModulo(ator),
                List.of(TipoEvento.values()),
                List.of(TipoLogistica.values()),
                subsistemasAtivos,
                membrosAtivos);
    }

    @Transactional(readOnly = true)
    public AgendaEventosResposta listar(
            Long usuarioId,
            TipoEvento tipo,
            LocalDate inicio,
            LocalDate fim,
            Long subsistemaId,
            boolean incluirCancelados,
            String busca) {
        return listar(usuarioId, tipo, inicio, fim, subsistemaId, incluirCancelados, false, busca);
    }

    @Transactional(readOnly = true)
    public AgendaEventosResposta listar(
            Long usuarioId,
            TipoEvento tipo,
            LocalDate inicio,
            LocalDate fim,
            Long subsistemaId,
            boolean incluirCancelados,
            boolean apenasProximos,
            String busca) {
        Usuario ator = buscarAtor(usuarioId);
        if (inicio != null && fim != null && fim.isBefore(inicio)) {
            throw new RegraDeNegocioException("A data final do filtro não pode ser anterior à data inicial.");
        }

        OffsetDateTime agora = relogio.agora();
        LocalDate hoje = relogio.hoje();
        LocalDate inicioEfetivo = inicio;
        LocalDate fimEfetivo = fim;
        if (apenasProximos && inicioEfetivo == null && fimEfetivo == null) {
            inicioEfetivo = hoje;
            fimEfetivo = hoje.plusDays(30);
        }
        OffsetDateTime inicioLimite = inicioEfetivo == null
                ? null
                : inicioEfetivo.atStartOfDay(CalendarioConfig.FUSO_DA_EQUIPE).toOffsetDateTime();
        OffsetDateTime fimExclusivo = fimEfetivo == null
                ? null
                : fimEfetivo.plusDays(1).atStartOfDay(CalendarioConfig.FUSO_DA_EQUIPE).toOffsetDateTime();
        String termo = busca == null || busca.isBlank() ? null : busca.trim().toLowerCase(Locale.ROOT);

        List<Evento> candidatos = eventos.listarCompletos().stream()
                .filter(e -> PoliticaEventos.podeVerEvento(ator, e))
                .filter(e -> tipo == null || e.getTipo() == tipo)
                .filter(e -> {
                    if (apenasProximos) {
                        SituacaoEvento situacao = e.situacaoNo(agora);
                        return situacao == SituacaoEvento.FUTURO || situacao == SituacaoEvento.EM_ANDAMENTO;
                    }
                    return incluirCancelados || !e.isCancelado();
                })
                .filter(e -> inicioLimite == null || !(e.getFimEm() != null ? e.getFimEm() : e.getInicioEm()).isBefore(inicioLimite))
                .filter(e -> fimExclusivo == null || e.getInicioEm().isBefore(fimExclusivo))
                .filter(e -> termo == null || contemTermo(e, termo))
                .toList();

        if (candidatos.isEmpty()) {
            return new AgendaEventosResposta(capacidadesModulo(ator), List.of());
        }

        List<Long> ids = candidatos.stream().map(Evento::getId).toList();
        Map<Long, ReuniaoDetalhe> mapaReunioes = carregarMapaReunioes(ids);
        Map<Long, CompeticaoDetalhe> mapaCompeticoes = carregarMapaCompeticoes(ids);
        Map<Long, List<EventoResponsavel>> mapaResponsaveis = carregarMapaResponsaveis(ids);
        Map<Long, SituacaoChamadaEvento> mapaChamadas = chamadas.situacoesPorEventos(ids);

        List<EventoResumoResposta> itens = candidatos.stream()
                .filter(e -> subsistemaId == null || participaDoSubsistema(mapaReunioes.get(e.getId()), subsistemaId))
                .map(e -> resumoEvento(
                        e,
                        ator,
                        mapaReunioes.get(e.getId()),
                        mapaCompeticoes.get(e.getId()),
                        mapaResponsaveis.getOrDefault(e.getId(), List.of()),
                        mapaChamadas.getOrDefault(e.getId(), SituacaoChamadaEvento.NAO_INICIADA),
                        hoje,
                        agora))
                .toList();

        return new AgendaEventosResposta(capacidadesModulo(ator), itens);
    }

    @Transactional(readOnly = true)
    public EventoDetalheResposta buscar(Long usuarioId, Long eventoId) {
        Usuario ator = buscarAtor(usuarioId);
        Evento evento = buscarEventoVisivel(ator, eventoId);
        return montarDetalhe(evento, ator);
    }

    @Transactional
    public EventoDetalheResposta criar(Long usuarioId, SalvarEventoRequisicao req) {
        Usuario ator = buscarAtor(usuarioId);
        if (!PoliticaEventos.podeCriarTipo(ator, req.tipo())) {
            throw new AcessoNegadoException("Seu Perfil não permite cadastrar este tipo de evento.");
        }
        validarCamposComuns(req);
        Usuario responsavelPrincipal = resolverResponsavelPrincipal(req.responsavelPrincipalUsuarioId());

        List<Subsistema> subsistemasReuniao = req.tipo() == TipoEvento.REUNIAO
                ? validarEResolverSubsistemasReuniao(ator, req.reuniao())
                : List.of();
        if (req.tipo() == TipoEvento.COMPETICAO) {
            validarCompeticao(req.competicao());
        }

        Evento evento = new Evento(
                req.tipo(),
                req.nome().trim(),
                normalizarTexto(req.descricao()),
                req.inicioEm(),
                req.fimEm(),
                normalizarTexto(req.localNome()),
                normalizarTexto(req.cidade()),
                normalizarUf(req.uf()),
                ator,
                responsavelPrincipal,
                relogio.agora());
        eventos.saveAndFlush(evento);

        if (req.tipo() == TipoEvento.REUNIAO) {
            ReuniaoEventoRequisicao r = req.reuniao();
            reunioes.save(new ReuniaoDetalhe(
                    evento.getId(),
                    normalizarTexto(r.pauta()),
                    normalizarTexto(r.resumo()),
                    r.semanal(),
                    r.dosGestores(),
                    subsistemasReuniao));
        } else if (req.tipo() == TipoEvento.COMPETICAO) {
            CompeticaoEventoRequisicao c = req.competicao();
            competicoes.save(new CompeticaoDetalhe(
                    evento.getId(),
                    normalizarTexto(c.edicao()),
                    normalizarTexto(c.desafioTecnico()),
                    normalizarTexto(c.modeloVeiculo()),
                    c.inscricaoInicio(),
                    c.inscricaoFim(),
                    normalizarTexto(c.observacoes())));
        }

        return montarDetalhe(evento, ator);
    }

    @Transactional
    public EventoDetalheResposta editar(Long usuarioId, Long eventoId, SalvarEventoRequisicao req) {
        Usuario ator = buscarAtor(usuarioId);
        Evento evento = buscarEventoVisivel(ator, eventoId);
        ReuniaoDetalhe reuniao = evento.getTipo() == TipoEvento.REUNIAO
                ? reunioes.buscarCompleto(evento.getId()).orElse(null)
                : null;

        if (!PoliticaEventos.podeGerenciarEvento(ator, evento, reuniao)) {
            throw new AcessoNegadoException("Você não tem permissão para editar este evento.");
        }
        if (evento.isCancelado()) {
            throw new RegraDeNegocioException("Eventos cancelados não podem ser editados.");
        }
        if (req.tipo() != evento.getTipo()) {
            throw new RegraDeNegocioException("Não é permitido alterar o tipo de um evento após o cadastro.");
        }

        validarCamposComuns(req);
        Usuario responsavelPrincipal = resolverResponsavelPrincipal(req.responsavelPrincipalUsuarioId());

        List<Subsistema> subsistemasReuniao = List.of();
        if (evento.getTipo() == TipoEvento.REUNIAO) {
            subsistemasReuniao = validarEResolverSubsistemasReuniao(ator, req.reuniao());
        } else if (evento.getTipo() == TipoEvento.COMPETICAO) {
            validarCompeticao(req.competicao());
        }

        evento.editar(
                req.nome().trim(),
                normalizarTexto(req.descricao()),
                req.inicioEm(),
                req.fimEm(),
                normalizarTexto(req.localNome()),
                normalizarTexto(req.cidade()),
                normalizarUf(req.uf()),
                responsavelPrincipal);

        if (evento.getTipo() == TipoEvento.REUNIAO) {
            ReuniaoEventoRequisicao r = req.reuniao();
            if (reuniao == null) {
                reunioes.save(new ReuniaoDetalhe(
                        evento.getId(),
                        normalizarTexto(r.pauta()),
                        normalizarTexto(r.resumo()),
                        r.semanal(),
                        r.dosGestores(),
                        subsistemasReuniao));
            } else {
                reuniao.atualizar(
                        normalizarTexto(r.pauta()),
                        normalizarTexto(r.resumo()),
                        r.semanal(),
                        r.dosGestores(),
                        subsistemasReuniao);
            }
        } else if (evento.getTipo() == TipoEvento.COMPETICAO) {
            CompeticaoEventoRequisicao c = req.competicao();
            CompeticaoDetalhe comp = competicoes.findById(evento.getId()).orElse(null);
            if (comp == null) {
                competicoes.save(new CompeticaoDetalhe(
                        evento.getId(),
                        normalizarTexto(c.edicao()),
                        normalizarTexto(c.desafioTecnico()),
                        normalizarTexto(c.modeloVeiculo()),
                        c.inscricaoInicio(),
                        c.inscricaoFim(),
                        normalizarTexto(c.observacoes())));
            } else {
                comp.atualizar(
                        normalizarTexto(c.edicao()),
                        normalizarTexto(c.desafioTecnico()),
                        normalizarTexto(c.modeloVeiculo()),
                        c.inscricaoInicio(),
                        c.inscricaoFim(),
                        normalizarTexto(c.observacoes()));
            }
        }

        return montarDetalhe(evento, ator);
    }

    @Transactional
    public EventoDetalheResposta designarResponsaveisChamada(
            Long usuarioId,
            Long eventoId,
            DesignarResponsaveisChamadaRequisicao req) {
        Usuario ator = buscarAtor(usuarioId);
        Evento evento = buscarEventoGerenciavelNaoCancelado(
                ator, eventoId, "Você não tem permissão para designar responsáveis deste evento.");

        if (req.responsaveis() != null) {
            aplicarResponsaveisCompletos(evento, req.responsaveis());
        } else if (req.usuarioIds() != null) {
            atualizarPapelOperacional(evento, req.usuarioIds(), true);
        } else {
            throw new RegraDeNegocioException("Informe a lista de responsáveis pelo evento.");
        }

        responsaveis.flush();
        return montarDetalhe(evento, ator);
    }

    @Transactional
    public EventoDetalheResposta designarResponsaveisLogistica(
            Long usuarioId,
            Long eventoId,
            DelegarResponsaveisLogisticaRequisicao req) {
        Usuario ator = buscarAtor(usuarioId);
        Evento evento = buscarEventoGerenciavelNaoCancelado(
                ator, eventoId, "Você não tem permissão para delegar logística deste evento.");
        atualizarPapelOperacional(evento, req.usuarioIds(), false);
        responsaveis.flush();
        return montarDetalhe(evento, ator);
    }

    @Transactional
    public EventoDetalheResposta remarcar(Long usuarioId, Long eventoId, RemarcarEventoRequisicao req) {
        Usuario ator = buscarAtor(usuarioId);
        Evento evento = buscarEventoGerenciavelNaoCancelado(
                ator, eventoId, "Você não tem permissão para remarcar este evento.");

        if (req.fimEm() != null && req.fimEm().isBefore(req.inicioEm())) {
            throw new RegraDeNegocioException("A data de término não pode ser anterior à data de início.");
        }
        if (mesmoInstante(evento.getInicioEm(), req.inicioEm()) && mesmoInstante(evento.getFimEm(), req.fimEm())) {
            throw new RegraDeNegocioException("Informe um novo horário diferente do atual para remarcar o evento.");
        }

        String motivoLimpo = normalizarTexto(req.motivo());
        if (chamadas.situacaoChamada(evento.getId()) == SituacaoChamadaEvento.FINALIZADA && motivoLimpo == null) {
            throw new RegraDeNegocioException(
                    "Informe o motivo da remarcação após a chamada final do evento.");
        }

        remarcacoes.save(new HistoricoRemarcacaoEvento(
                evento,
                evento.getInicioEm(),
                evento.getFimEm(),
                req.inicioEm(),
                req.fimEm(),
                motivoLimpo,
                ator,
                relogio.agora()));
        evento.remarcar(req.inicioEm(), req.fimEm());
        return montarDetalhe(evento, ator);
    }

    @Transactional(readOnly = true)
    public List<HistoricoRemarcacaoEventoResposta> listarRemarcacoes(Long usuarioId, Long eventoId) {
        Usuario ator = buscarAtor(usuarioId);
        Evento evento = buscarEventoVisivel(ator, eventoId);
        return remarcacoes.listarPorEvento(evento.getId()).stream()
                .map(h -> new HistoricoRemarcacaoEventoResposta(
                        h.getId(),
                        h.getInicioAnterior(),
                        h.getFimAnterior(),
                        h.getInicioNovo(),
                        h.getFimNovo(),
                        h.getMotivo(),
                        new EventoDetalheResposta.AutorResumo(
                                h.getAlteradoPor().getId(),
                                h.getAlteradoPor().getNome()),
                        h.getAlteradoEm()))
                .toList();
    }

    @Transactional
    public EventoDetalheResposta cancelar(Long usuarioId, Long eventoId, CancelarEventoRequisicao req) {
        Usuario ator = buscarAtor(usuarioId);
        Evento evento = buscarEventoGerenciavelNaoCancelado(
                ator,
                eventoId,
                "Apenas Capitão, Gestor ou o Líder do único Subsistema participante pode cancelar este compromisso.");

        String motivoLimpo = normalizarTexto(req.motivo());
        if (motivoLimpo == null) {
            throw new RegraDeNegocioException("Informe o motivo do cancelamento.");
        }
        evento.cancelar(ator, motivoLimpo, relogio.agora());
        return montarDetalhe(evento, ator);
    }

    private static boolean mesmoInstante(OffsetDateTime a, OffsetDateTime b) {
        Instant ia = a == null ? null : a.toInstant();
        Instant ib = b == null ? null : b.toInstant();
        return Objects.equals(ia, ib);
    }

    public Evento buscarEventoGerenciavelNaoCancelado(Usuario ator, Long eventoId, String mensagemPermissao) {
        Evento evento = buscarEventoVisivel(ator, eventoId);
        ReuniaoDetalhe reuniao = evento.getTipo() == TipoEvento.REUNIAO
                ? reunioes.buscarCompleto(evento.getId()).orElse(null)
                : null;
        if (!PoliticaEventos.podeGerenciarEvento(ator, evento, reuniao)) {
            throw new AcessoNegadoException(mensagemPermissao);
        }
        if (evento.isCancelado()) {
            throw new RegraDeNegocioException("Eventos cancelados não permitem alterações.");
        }
        return evento;
    }

    public void atualizarPapelOperacional(Evento evento, Collection<Long> usuarioIds, boolean atualizarChamada) {
        Set<Long> idsSelecionados = new LinkedHashSet<>(usuarioIds == null ? List.of() : usuarioIds);
        Map<Long, Usuario> validos = validarResponsaveisOperacionais(idsSelecionados);

        Map<Long, EventoResponsavel> atuais = responsaveis.listarPorEvento(evento.getId()).stream()
                .collect(Collectors.toMap(r -> r.getUsuario().getId(), Function.identity(), (a, b) -> a, LinkedHashMap::new));

        for (EventoResponsavel atual : atuais.values()) {
            boolean selecionado = idsSelecionados.contains(atual.getUsuario().getId());
            if (atualizarChamada) {
                atual.definirRegistraParticipacao(selecionado);
            } else {
                atual.definirGerenciaLogistica(selecionado);
            }
            if (!atual.isRegistraParticipacao() && !atual.isGerenciaLogistica()) {
                responsaveis.delete(atual);
            }
        }

        for (Long idNovo : idsSelecionados) {
            if (!atuais.containsKey(idNovo)) {
                responsaveis.save(new EventoResponsavel(
                        evento,
                        validos.get(idNovo),
                        atualizarChamada,
                        !atualizarChamada));
            }
        }
    }

    private void aplicarResponsaveisCompletos(
            Evento evento,
            List<DesignarResponsaveisChamadaRequisicao.ItemResponsavelRequisicao> itens) {
        Map<Long, DesignarResponsaveisChamadaRequisicao.ItemResponsavelRequisicao> desejados = new LinkedHashMap<>();
        for (DesignarResponsaveisChamadaRequisicao.ItemResponsavelRequisicao item : itens) {
            if (!item.registraParticipacao() && !item.gerenciaLogistica()) {
                throw new RegraDeNegocioException(
                        "Cada responsável deve possuir ao menos a função de chamada ou de logística.");
            }
            if (desejados.put(item.usuarioId(), item) != null) {
                throw new RegraDeNegocioException("Não repita o mesmo integrante na lista de responsáveis.");
            }
        }
        Map<Long, Usuario> validos = validarResponsaveisOperacionais(desejados.keySet());
        Map<Long, EventoResponsavel> atuais = responsaveis.listarPorEvento(evento.getId()).stream()
                .collect(Collectors.toMap(r -> r.getUsuario().getId(), Function.identity(), (a, b) -> a, LinkedHashMap::new));

        for (EventoResponsavel atual : atuais.values()) {
            var item = desejados.get(atual.getUsuario().getId());
            if (item == null) {
                responsaveis.delete(atual);
            } else {
                atual.definirPapeis(item.registraParticipacao(), item.gerenciaLogistica());
            }
        }
        for (var entry : desejados.entrySet()) {
            if (!atuais.containsKey(entry.getKey())) {
                var item = entry.getValue();
                responsaveis.save(new EventoResponsavel(
                        evento,
                        validos.get(entry.getKey()),
                        item.registraParticipacao(),
                        item.gerenciaLogistica()));
            }
        }
    }

    private Map<Long, Usuario> validarResponsaveisOperacionais(Collection<Long> usuarioIds) {
        if (usuarioIds.isEmpty()) {
            return Map.of();
        }
        List<Usuario> encontrados = usuarios.buscarCompletosPorIds(usuarioIds);
        if (encontrados.size() != usuarioIds.size()) {
            throw new NaoEncontradoException("Um ou mais usuários informados não foram encontrados.");
        }
        Map<Long, Usuario> mapa = new LinkedHashMap<>();
        for (Usuario usuario : encontrados) {
            if (!usuario.isAtivo()) {
                throw new RegraDeNegocioException(
                        "O usuário " + usuario.getNome() + " está inativo e não pode ser designado.");
            }
            if (usuario.getPerfil() == Perfil.ORIENTADOR) {
                throw new RegraDeNegocioException(
                        "Orientadores não podem assumir responsabilidades operacionais em eventos.");
            }
            mapa.put(usuario.getId(), usuario);
        }
        return mapa;
    }

    public EventoDetalheResposta montarDetalhe(Evento evento, Usuario ator) {
        OffsetDateTime agora = relogio.agora();
        LocalDate hoje = relogio.hoje();
        ReuniaoDetalhe reuniao = evento.getTipo() == TipoEvento.REUNIAO
                ? reunioes.buscarCompleto(evento.getId()).orElse(null)
                : null;
        CompeticaoDetalhe competicao = evento.getTipo() == TipoEvento.COMPETICAO
                ? competicoes.findById(evento.getId()).orElse(null)
                : null;
        List<EventoResponsavel> listaResponsaveis = responsaveis.listarPorEvento(evento.getId());
        SituacaoChamadaEvento situacaoChamada = chamadas.situacaoChamada(evento.getId());

        EventoDetalheResposta.CancelamentoEventoResposta cancelamento = evento.isCancelado()
                ? new EventoDetalheResposta.CancelamentoEventoResposta(
                        evento.getCanceladoEm(),
                        evento.getCanceladoPor() == null
                                ? null
                                : new EventoDetalheResposta.AutorResumo(evento.getCanceladoPor().getId(),
                                        evento.getCanceladoPor().getNome()),
                        evento.getMotivoCancelamento())
                : null;

        return new EventoDetalheResposta(
                evento.getId(),
                evento.getTipo(),
                evento.situacaoNo(agora),
                situacaoChamada,
                evento.getNome(),
                evento.getDescricao(),
                evento.getInicioEm(),
                evento.getFimEm(),
                evento.getLocalNome(),
                evento.getCidade(),
                evento.getUf(),
                new EventoDetalheResposta.AutorResumo(evento.getCriadoPor().getId(), evento.getCriadoPor().getNome()),
                evento.getResponsavelPrincipal() == null ? null : resumoUsuario(evento.getResponsavelPrincipal()),
                evento.getCriadoEm(),
                cancelamento,
                reuniao == null ? null : resumoReuniao(reuniao),
                competicao == null ? null : resumoCompeticao(competicao, hoje),
                listaResponsaveis.stream()
                        .map(r -> new EventoResponsavelResposta(
                                resumoUsuario(r.getUsuario()),
                                r.isRegistraParticipacao(),
                                r.isGerenciaLogistica()))
                        .toList(),
                capacidadesEvento(ator, evento, reuniao, competicao, listaResponsaveis, hoje));
    }

    public Usuario buscarAtor(Long usuarioId) {
        return usuarios.buscarCompleto(usuarioId)
                .orElseThrow(() -> new NaoEncontradoException("Usuário autenticado não encontrado."));
    }

    public Evento buscarEventoVisivel(Usuario ator, Long eventoId) {
        Evento evento = eventos.buscarCompleto(eventoId)
                .orElseThrow(() -> new NaoEncontradoException("Evento não encontrado."));
        if (!PoliticaEventos.podeVerEvento(ator, evento)) {
            throw new NaoEncontradoException("Evento não encontrado.");
        }
        return evento;
    }

    public static OpcoesEventosResposta.UsuarioResumo resumoUsuario(Usuario usuario) {
        return new OpcoesEventosResposta.UsuarioResumo(
                usuario.getId(),
                usuario.getNome(),
                usuario.isAtivo(),
                usuario.getPerfil());
    }

    private CapacidadesModuloEventosResposta capacidadesModulo(Usuario ator) {
        List<TipoEvento> criaveis = PoliticaEventos.tiposCriaveis(ator);
        return new CapacidadesModuloEventosResposta(
                PoliticaEventos.ehGestaoSuperior(ator),
                ator.getPerfil() == Perfil.LIDER && !criaveis.isEmpty(),
                criaveis);
    }

    private CapacidadesEventoResposta capacidadesEvento(
            Usuario ator,
            Evento evento,
            ReuniaoDetalhe reuniao,
            CompeticaoDetalhe competicao,
            Collection<EventoResponsavel> listaResponsaveis,
            LocalDate hoje) {
        boolean podeGerenciar = !evento.isCancelado() && PoliticaEventos.podeGerenciarEvento(ator, evento, reuniao);
        boolean ehGestaoCompeticao = !evento.isCancelado()
                && evento.getTipo() == TipoEvento.COMPETICAO
                && PoliticaEventos.ehGestaoSuperior(ator);
        return new CapacidadesEventoResposta(
                podeGerenciar,
                podeGerenciar,
                podeGerenciar,
                podeGerenciar,
                PoliticaEventos.podeGerenciarLogistica(ator, evento, listaResponsaveis),
                ehGestaoCompeticao,
                PoliticaEventos.podeAutoInscrever(ator, evento, competicao, hoje),
                ehGestaoCompeticao);
    }

    private EventoResumoResposta resumoEvento(
            Evento evento,
            Usuario ator,
            ReuniaoDetalhe reuniao,
            CompeticaoDetalhe competicao,
            List<EventoResponsavel> listaResponsaveis,
            SituacaoChamadaEvento situacaoChamada,
            LocalDate hoje,
            OffsetDateTime agora) {
        List<OpcoesEventosResposta.SubsistemaResumo> subsistemasReuniao = reuniao == null
                ? List.of()
                : reuniao.getSubsistemas().stream()
                        .sorted(Comparator.comparing(Subsistema::getNome, String.CASE_INSENSITIVE_ORDER))
                        .map(s -> new OpcoesEventosResposta.SubsistemaResumo(s.getId(), s.getNome(), s.isAtivo()))
                        .toList();

        return new EventoResumoResposta(
                evento.getId(),
                evento.getTipo(),
                evento.situacaoNo(agora),
                situacaoChamada,
                evento.getNome(),
                evento.getInicioEm(),
                evento.getFimEm(),
                evento.getLocalNome(),
                evento.getCidade(),
                evento.getUf(),
                evento.getResponsavelPrincipal() == null ? null : resumoUsuario(evento.getResponsavelPrincipal()),
                reuniao != null && reuniao.isSemanal(),
                reuniao != null && reuniao.isDosGestores(),
                subsistemasReuniao,
                capacidadesEvento(ator, evento, reuniao, competicao, listaResponsaveis, hoje),
                "/eventos/" + evento.getId());
    }

    private static ReuniaoEventoResposta resumoReuniao(ReuniaoDetalhe reuniao) {
        List<OpcoesEventosResposta.SubsistemaResumo> lista = reuniao.getSubsistemas().stream()
                .sorted(Comparator.comparing(Subsistema::getNome, String.CASE_INSENSITIVE_ORDER))
                .map(s -> new OpcoesEventosResposta.SubsistemaResumo(s.getId(), s.getNome(), s.isAtivo()))
                .toList();
        return new ReuniaoEventoResposta(
                reuniao.getPauta(),
                reuniao.getResumo(),
                reuniao.isSemanal(),
                reuniao.isDosGestores(),
                lista);
    }

    private CompeticaoEventoResposta resumoCompeticao(CompeticaoDetalhe competicao, LocalDate hoje) {
        long ativas = inscricoes.countByCompeticaoEventoIdAndStatusIn(
                competicao.getEventoId(),
                List.of(StatusInscricaoCompeticao.PENDENTE, StatusInscricaoCompeticao.CONFIRMADA));
        long confirmadas = inscricoes.countByCompeticaoEventoIdAndStatus(
                competicao.getEventoId(),
                StatusInscricaoCompeticao.CONFIRMADA);
        return new CompeticaoEventoResposta(
                competicao.getEdicao(),
                competicao.getDesafioTecnico(),
                competicao.getModeloVeiculo(),
                competicao.getInscricaoInicio(),
                competicao.getInscricaoFim(),
                competicao.janelaAbertaEm(hoje),
                competicao.getObservacoes(),
                ativas,
                confirmadas);
    }

    private void validarCamposComuns(SalvarEventoRequisicao req) {
        if (req.fimEm() != null && req.fimEm().isBefore(req.inicioEm())) {
            throw new RegraDeNegocioException("A data de término não pode ser anterior à data de início.");
        }
        normalizarUf(req.uf());
    }

    private Usuario resolverResponsavelPrincipal(Long usuarioId) {
        if (usuarioId == null) {
            return null;
        }
        Usuario responsavel = usuarios.buscarCompleto(usuarioId)
                .orElseThrow(() -> new NaoEncontradoException("Responsável principal não encontrado."));
        if (!responsavel.isAtivo()) {
            throw new RegraDeNegocioException("O responsável principal precisa estar ativo na equipe.");
        }
        return responsavel;
    }

    private List<Subsistema> validarEResolverSubsistemasReuniao(Usuario ator, ReuniaoEventoRequisicao req) {
        if (req == null) {
            throw new RegraDeNegocioException("Informe os detalhes da reunião.");
        }
        Set<Long> idsSolicitados = req.subsistemaIds() == null
                ? Set.of()
                : new LinkedHashSet<>(req.subsistemaIds());

        if (ator.getPerfil() == Perfil.LIDER) {
            Long meuSubsistemaId = ator.getSubsistema() == null ? null : ator.getSubsistema().getId();
            if (req.dosGestores() || idsSolicitados.size() != 1 || !idsSolicitados.contains(meuSubsistemaId)) {
                throw new AcessoNegadoException(
                        "Líderes só podem cadastrar ou editar reuniões exclusivas do próprio Subsistema.");
            }
        }

        if (!req.dosGestores() && idsSolicitados.isEmpty()) {
            throw new RegraDeNegocioException("Selecione ao menos um Subsistema para a reunião ou marque-a como dos Gestores.");
        }
        if (idsSolicitados.isEmpty()) {
            return List.of();
        }
        List<Subsistema> encontrados = subsistemas.findAllById(idsSolicitados);
        if (encontrados.size() != idsSolicitados.size()) {
            throw new RegraDeNegocioException("Um ou mais Subsistemas informados não existem.");
        }
        return encontrados;
    }

    private static void validarCompeticao(CompeticaoEventoRequisicao req) {
        if (req == null) {
            throw new RegraDeNegocioException("Informe os detalhes da competição.");
        }
        if (req.inscricaoInicio() != null
                && req.inscricaoFim() != null
                && req.inscricaoFim().isBefore(req.inscricaoInicio())) {
            throw new RegraDeNegocioException("O fim do período de inscrições não pode ser anterior ao início.");
        }
    }

    private static String normalizarUf(String uf) {
        if (uf == null || uf.isBlank()) {
            return null;
        }
        String limpa = uf.trim().toUpperCase(Locale.ROOT);
        if (!limpa.matches("[A-Z]{2}")) {
            throw new RegraDeNegocioException("Informe uma UF válida com 2 letras.");
        }
        return limpa;
    }

    public static String normalizarTexto(String texto) {
        if (texto == null) {
            return null;
        }
        String limpo = texto.trim();
        return limpo.isEmpty() ? null : limpo;
    }

    private static boolean contemTermo(Evento e, String termo) {
        return contem(e.getNome(), termo)
                || contem(e.getDescricao(), termo)
                || contem(e.getLocalNome(), termo)
                || contem(e.getCidade(), termo);
    }

    private static boolean contem(String campo, String termo) {
        return campo != null && campo.toLowerCase(Locale.ROOT).contains(termo);
    }

    private static boolean participaDoSubsistema(ReuniaoDetalhe reuniao, Long subsistemaId) {
        return reuniao != null && reuniao.participaDoSubsistema(subsistemaId);
    }

    private Map<Long, ReuniaoDetalhe> carregarMapaReunioes(Collection<Long> ids) {
        return reunioes.buscarCompletos(ids).stream()
                .collect(Collectors.toMap(ReuniaoDetalhe::getEventoId, Function.identity()));
    }

    private Map<Long, CompeticaoDetalhe> carregarMapaCompeticoes(Collection<Long> ids) {
        return competicoes.findByEventoIdIn(ids).stream()
                .collect(Collectors.toMap(CompeticaoDetalhe::getEventoId, Function.identity()));
    }

    private Map<Long, List<EventoResponsavel>> carregarMapaResponsaveis(Collection<Long> ids) {
        return responsaveis.listarPorEventos(ids).stream()
                .collect(Collectors.groupingBy(r -> r.getEvento().getId()));
    }
}
