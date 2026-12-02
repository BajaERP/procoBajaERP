package com.procobajaerp.backend.eventos.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.equipe.domain.Usuario;
import com.procobajaerp.backend.equipe.repository.UsuarioRepository;
import com.procobajaerp.backend.eventos.domain.CompeticaoDetalhe;
import com.procobajaerp.backend.eventos.domain.Evento;
import com.procobajaerp.backend.eventos.domain.InscricaoCompeticao;
import com.procobajaerp.backend.eventos.domain.PoliticaEventos;
import com.procobajaerp.backend.eventos.domain.StatusInscricaoCompeticao;
import com.procobajaerp.backend.eventos.domain.TipoEvento;
import com.procobajaerp.backend.eventos.dto.AtualizarInscricaoCompeticaoRequisicao;
import com.procobajaerp.backend.eventos.dto.CriarInscricaoCompeticaoRequisicao;
import com.procobajaerp.backend.eventos.dto.InscricaoCompeticaoResposta;
import com.procobajaerp.backend.eventos.repository.CompeticaoDetalheRepository;
import com.procobajaerp.backend.eventos.repository.InscricaoCompeticaoRepository;
import com.procobajaerp.backend.shared.AcessoNegadoException;
import com.procobajaerp.backend.shared.ConflitoException;
import com.procobajaerp.backend.shared.NaoEncontradoException;
import com.procobajaerp.backend.shared.RegraDeNegocioException;

@Service
public class InscricaoCompeticaoService {

    private final EventoService eventos;
    private final CompeticaoDetalheRepository competicoes;
    private final InscricaoCompeticaoRepository inscricoes;
    private final UsuarioRepository usuarios;
    private final RelogioEventos relogio;

    public InscricaoCompeticaoService(
            EventoService eventos,
            CompeticaoDetalheRepository competicoes,
            InscricaoCompeticaoRepository inscricoes,
            UsuarioRepository usuarios,
            RelogioEventos relogio) {
        this.eventos = eventos;
        this.competicoes = competicoes;
        this.inscricoes = inscricoes;
        this.usuarios = usuarios;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public List<InscricaoCompeticaoResposta> listar(Long usuarioId, Long eventoId) {
        Usuario ator = eventos.buscarAtor(usuarioId);
        Evento evento = eventos.buscarEventoVisivel(ator, eventoId);
        exigirCompeticao(evento);
        return inscricoes.listarPorCompeticao(evento.getId()).stream()
                .map(InscricaoCompeticaoService::resposta)
                .toList();
    }

    @Transactional
    public InscricaoCompeticaoResposta inscrever(
            Long usuarioId,
            Long eventoId,
            CriarInscricaoCompeticaoRequisicao req) {
        Usuario ator = eventos.buscarAtor(usuarioId);
        Evento evento = eventos.buscarEventoVisivel(ator, eventoId);
        exigirCompeticaoNaoCancelada(evento);

        CompeticaoDetalhe competicao = competicoes.travar(evento.getId())
                .orElseThrow(() -> new RegraDeNegocioException("Detalhes da competição não encontrados."));

        Long alvoId = req == null || req.usuarioId() == null ? ator.getId() : req.usuarioId();
        boolean autoInscricao = alvoId.equals(ator.getId());

        if (autoInscricao && ator.getPerfil() == Perfil.ORIENTADOR) {
            throw new AcessoNegadoException("Orientadores não podem se inscrever em competições.");
        }
        if (!autoInscricao && !PoliticaEventos.ehGestaoSuperior(ator)) {
            throw new AcessoNegadoException("Apenas Capitão ou Gestor pode administrar inscrições de terceiros.");
        }

        Usuario alvo = autoInscricao ? ator : usuarios.buscarCompleto(alvoId)
                .orElseThrow(() -> new NaoEncontradoException("Integrante informado não encontrado."));
        if (!alvo.isAtivo()) {
            throw new RegraDeNegocioException("Integrantes inativos não podem ser inscritos em competições.");
        }
        if (alvo.getPerfil() == Perfil.ORIENTADOR) {
            throw new RegraDeNegocioException("Orientadores não participam da lista de inscritos da competição.");
        }

        LocalDate hoje = relogio.hoje();
        if (autoInscricao && !PoliticaEventos.ehGestaoSuperior(ator) && !competicao.janelaAbertaEm(hoje)) {
            throw new RegraDeNegocioException("O período de inscrições desta competição está encerrado ou ainda não começou.");
        }

        StatusInscricaoCompeticao statusInicial = resolverStatusInicial(ator, autoInscricao, req);
        String observacoes = req == null ? null : EventoService.normalizarTexto(req.observacoes());

        InscricaoCompeticao existente = inscricoes.buscarPorCompeticaoEUsuario(competicao.getEventoId(), alvo.getId())
                .orElse(null);
        if (existente != null) {
            if (existente.isAtiva()) {
                throw new ConflitoException("Este integrante já possui uma inscrição ativa nesta competição.");
            }
            existente.reabrir(statusInicial, hoje, observacoes);
            return resposta(existente);
        }

        InscricaoCompeticao nova = new InscricaoCompeticao(competicao, alvo, statusInicial, hoje, observacoes);
        inscricoes.saveAndFlush(nova);
        return resposta(nova);
    }

    @Transactional
    public InscricaoCompeticaoResposta atualizar(
            Long usuarioId,
            Long eventoId,
            Long inscricaoId,
            AtualizarInscricaoCompeticaoRequisicao req) {
        Usuario ator = eventos.buscarAtor(usuarioId);
        Evento evento = eventos.buscarEventoVisivel(ator, eventoId);
        exigirCompeticaoNaoCancelada(evento);

        InscricaoCompeticao inscricao = inscricoes.buscarPorIdECompeticao(inscricaoId, evento.getId())
                .orElseThrow(() -> new NaoEncontradoException("Inscrição não encontrada nesta competição."));

        boolean ehGestao = PoliticaEventos.ehGestaoSuperior(ator);
        boolean ehProprioTitular = inscricao.getUsuario().getId().equals(ator.getId())
                && ator.getPerfil() != Perfil.ORIENTADOR;

        if (!ehGestao) {
            if (!ehProprioTitular || req.status() != StatusInscricaoCompeticao.CANCELADA) {
                throw new AcessoNegadoException(
                        "Você só pode cancelar a sua própria inscrição; confirmação e administração exigem Capitão ou Gestor.");
            }
        }

        inscricao.atualizar(req.status(), EventoService.normalizarTexto(req.observacoes()));
        return resposta(inscricao);
    }

    @Transactional
    public InscricaoCompeticaoResposta cancelarMinha(Long usuarioId, Long eventoId) {
        Usuario ator = eventos.buscarAtor(usuarioId);
        Evento evento = eventos.buscarEventoVisivel(ator, eventoId);
        exigirCompeticaoNaoCancelada(evento);

        if (ator.getPerfil() == Perfil.ORIENTADOR) {
            throw new AcessoNegadoException("Orientadores não possuem inscrição em competições.");
        }

        InscricaoCompeticao inscricao = inscricoes.buscarPorCompeticaoEUsuario(evento.getId(), ator.getId())
                .filter(InscricaoCompeticao::isAtiva)
                .orElseThrow(() -> new NaoEncontradoException("Você não possui inscrição ativa nesta competição."));

        inscricao.atualizar(StatusInscricaoCompeticao.CANCELADA, inscricao.getObservacoes());
        return resposta(inscricao);
    }

    private static StatusInscricaoCompeticao resolverStatusInicial(
            Usuario ator,
            boolean autoInscricao,
            CriarInscricaoCompeticaoRequisicao req) {
        if (req == null || req.status() == null) {
            return StatusInscricaoCompeticao.PENDENTE;
        }
        if (req.status() == StatusInscricaoCompeticao.CANCELADA) {
            throw new RegraDeNegocioException("Uma nova inscrição deve iniciar como PENDENTE ou CONFIRMADA.");
        }
        if (!PoliticaEventos.ehGestaoSuperior(ator) && req.status() == StatusInscricaoCompeticao.CONFIRMADA) {
            throw new AcessoNegadoException("Apenas Capitão ou Gestor pode criar inscrição já confirmada.");
        }
        if (autoInscricao && !PoliticaEventos.ehGestaoSuperior(ator)) {
            return StatusInscricaoCompeticao.PENDENTE;
        }
        return req.status();
    }

    private static void exigirCompeticao(Evento evento) {
        if (evento.getTipo() != TipoEvento.COMPETICAO) {
            throw new RegraDeNegocioException("Inscrições estão disponíveis apenas para eventos do tipo COMPETICAO.");
        }
    }

    private static void exigirCompeticaoNaoCancelada(Evento evento) {
        exigirCompeticao(evento);
        if (evento.isCancelado()) {
            throw new RegraDeNegocioException("Competições canceladas não aceitam alterações de inscrição.");
        }
    }

    private static InscricaoCompeticaoResposta resposta(InscricaoCompeticao inscricao) {
        return new InscricaoCompeticaoResposta(
                inscricao.getId(),
                inscricao.getCompeticao().getEventoId(),
                EventoService.resumoUsuario(inscricao.getUsuario()),
                inscricao.getStatus(),
                inscricao.getDataInscricao(),
                inscricao.getObservacoes());
    }
}
