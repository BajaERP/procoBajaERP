package com.procobajaerp.backend.eventos.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.procobajaerp.backend.equipe.domain.Usuario;
import com.procobajaerp.backend.eventos.domain.Evento;
import com.procobajaerp.backend.eventos.domain.EventoResponsavel;
import com.procobajaerp.backend.eventos.domain.LogisticaEvento;
import com.procobajaerp.backend.eventos.domain.PoliticaEventos;
import com.procobajaerp.backend.eventos.dto.LogisticaEventoResposta;
import com.procobajaerp.backend.eventos.dto.SalvarLogisticaEventoRequisicao;
import com.procobajaerp.backend.eventos.repository.EventoResponsavelRepository;
import com.procobajaerp.backend.eventos.repository.LogisticaEventoRepository;
import com.procobajaerp.backend.shared.AcessoNegadoException;
import com.procobajaerp.backend.shared.NaoEncontradoException;
import com.procobajaerp.backend.shared.RegraDeNegocioException;

@Service
public class LogisticaEventoService {

    private final EventoService eventos;
    private final LogisticaEventoRepository logisticas;
    private final EventoResponsavelRepository responsaveis;

    public LogisticaEventoService(
            EventoService eventos,
            LogisticaEventoRepository logisticas,
            EventoResponsavelRepository responsaveis) {
        this.eventos = eventos;
        this.logisticas = logisticas;
        this.responsaveis = responsaveis;
    }

    @Transactional(readOnly = true)
    public List<LogisticaEventoResposta> listar(Long usuarioId, Long eventoId) {
        Usuario ator = eventos.buscarAtor(usuarioId);
        Evento evento = eventos.buscarEventoVisivel(ator, eventoId);
        return logisticas.listarPorEvento(evento.getId()).stream()
                .map(LogisticaEventoService::resposta)
                .toList();
    }

    @Transactional
    public LogisticaEventoResposta criar(Long usuarioId, Long eventoId, SalvarLogisticaEventoRequisicao req) {
        Usuario ator = eventos.buscarAtor(usuarioId);
        Evento evento = exigirPermissaoLogistica(ator, eventoId);
        DadosNormalizados dados = validarENormalizar(req);

        LogisticaEvento novo = new LogisticaEvento(
                evento,
                req.tipo(),
                dados.descricao(),
                dados.localReferencia(),
                req.inicioEm(),
                req.fimEm(),
                req.transporteCompartilhado(),
                dados.equipeParceira(),
                req.auxilioRecebido(),
                dados.instituicaoAuxilio(),
                dados.descricaoAuxilio(),
                dados.observacoes());
        logisticas.saveAndFlush(novo);
        return resposta(novo);
    }

    @Transactional
    public LogisticaEventoResposta editar(
            Long usuarioId,
            Long eventoId,
            Long logisticaId,
            SalvarLogisticaEventoRequisicao req) {
        Usuario ator = eventos.buscarAtor(usuarioId);
        Evento evento = exigirPermissaoLogistica(ator, eventoId);
        LogisticaEvento item = logisticas.findByIdAndEventoId(logisticaId, evento.getId())
                .orElseThrow(() -> new NaoEncontradoException("Item de logística não encontrado neste evento."));
        DadosNormalizados dados = validarENormalizar(req);

        item.atualizar(
                req.tipo(),
                dados.descricao(),
                dados.localReferencia(),
                req.inicioEm(),
                req.fimEm(),
                req.transporteCompartilhado(),
                dados.equipeParceira(),
                req.auxilioRecebido(),
                dados.instituicaoAuxilio(),
                dados.descricaoAuxilio(),
                dados.observacoes());
        return resposta(item);
    }

    @Transactional
    public void remover(Long usuarioId, Long eventoId, Long logisticaId) {
        Usuario ator = eventos.buscarAtor(usuarioId);
        Evento evento = exigirPermissaoLogistica(ator, eventoId);
        LogisticaEvento item = logisticas.findByIdAndEventoId(logisticaId, evento.getId())
                .orElseThrow(() -> new NaoEncontradoException("Item de logística não encontrado neste evento."));
        logisticas.delete(item);
    }

    private Evento exigirPermissaoLogistica(Usuario ator, Long eventoId) {
        Evento evento = eventos.buscarEventoVisivel(ator, eventoId);
        if (evento.isCancelado()) {
            throw new RegraDeNegocioException("Eventos cancelados não permitem alterações de logística.");
        }
        List<EventoResponsavel> lista = responsaveis.listarPorEvento(evento.getId());
        if (!PoliticaEventos.podeGerenciarLogistica(ator, evento, lista)) {
            throw new AcessoNegadoException("Você não tem permissão para gerenciar a logística deste evento.");
        }
        return evento;
    }

    private static DadosNormalizados validarENormalizar(SalvarLogisticaEventoRequisicao req) {
        if (req.inicioEm() != null && req.fimEm() != null && req.fimEm().isBefore(req.inicioEm())) {
            throw new RegraDeNegocioException("O término do item logístico não pode ser anterior ao início.");
        }
        String instituicao = EventoService.normalizarTexto(req.instituicaoAuxilio());
        String descricaoAuxilio = EventoService.normalizarTexto(req.descricaoAuxilio());
        if (req.auxilioRecebido() && instituicao == null) {
            throw new RegraDeNegocioException("Informe a instituição concedente quando o item receber auxílio.");
        }
        if (!req.auxilioRecebido() && (instituicao != null || descricaoAuxilio != null)) {
            throw new RegraDeNegocioException(
                    "Instituição e descrição de auxílio só podem ser preenchidas quando houver auxílio recebido.");
        }
        return new DadosNormalizados(
                EventoService.normalizarTexto(req.descricao()),
                EventoService.normalizarTexto(req.localReferencia()),
                EventoService.normalizarTexto(req.equipeParceira()),
                instituicao,
                descricaoAuxilio,
                EventoService.normalizarTexto(req.observacoes()));
    }

    private static LogisticaEventoResposta resposta(LogisticaEvento l) {
        return new LogisticaEventoResposta(
                l.getId(),
                l.getEvento().getId(),
                l.getTipo(),
                l.getDescricao(),
                l.getLocalReferencia(),
                l.getInicioEm(),
                l.getFimEm(),
                l.getTransporteCompartilhado(),
                l.getEquipeParceira(),
                l.isAuxilioRecebido(),
                l.getInstituicaoAuxilio(),
                l.getDescricaoAuxilio(),
                l.getObservacoes());
    }

    private record DadosNormalizados(
            String descricao,
            String localReferencia,
            String equipeParceira,
            String instituicaoAuxilio,
            String descricaoAuxilio,
            String observacoes) {
    }
}
