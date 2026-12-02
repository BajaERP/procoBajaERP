package com.procobajaerp.backend.eventos.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.procobajaerp.backend.equipe.domain.Usuario;
import com.procobajaerp.backend.eventos.domain.CompeticaoDetalhe;
import com.procobajaerp.backend.eventos.domain.Evento;
import com.procobajaerp.backend.eventos.domain.PoliticaEventos;
import com.procobajaerp.backend.eventos.domain.ResultadoCompeticao;
import com.procobajaerp.backend.eventos.domain.TipoEvento;
import com.procobajaerp.backend.eventos.dto.ResultadoCompeticaoResposta;
import com.procobajaerp.backend.eventos.dto.SalvarResultadoCompeticaoRequisicao;
import com.procobajaerp.backend.eventos.repository.CompeticaoDetalheRepository;
import com.procobajaerp.backend.eventos.repository.ResultadoCompeticaoRepository;
import com.procobajaerp.backend.shared.AcessoNegadoException;
import com.procobajaerp.backend.shared.NaoEncontradoException;
import com.procobajaerp.backend.shared.RegraDeNegocioException;

@Service
public class ResultadoCompeticaoService {

    private final EventoService eventos;
    private final CompeticaoDetalheRepository competicoes;
    private final ResultadoCompeticaoRepository resultados;

    public ResultadoCompeticaoService(
            EventoService eventos,
            CompeticaoDetalheRepository competicoes,
            ResultadoCompeticaoRepository resultados) {
        this.eventos = eventos;
        this.competicoes = competicoes;
        this.resultados = resultados;
    }

    @Transactional(readOnly = true)
    public List<ResultadoCompeticaoResposta> listar(Long usuarioId, Long eventoId) {
        Usuario ator = eventos.buscarAtor(usuarioId);
        Evento evento = eventos.buscarEventoVisivel(ator, eventoId);
        exigirCompeticao(evento);
        return resultados.listarPorCompeticao(evento.getId()).stream()
                .map(ResultadoCompeticaoService::resposta)
                .toList();
    }

    @Transactional
    public ResultadoCompeticaoResposta criar(
            Long usuarioId,
            Long eventoId,
            SalvarResultadoCompeticaoRequisicao req) {
        Usuario ator = eventos.buscarAtor(usuarioId);
        Evento evento = exigirPermissaoGestaoCompeticao(ator, eventoId);
        CompeticaoDetalhe competicao = competicoes.findById(evento.getId())
                .orElseThrow(() -> new RegraDeNegocioException("Detalhes da competição não encontrados."));
        String descricao = validarEExtrairDescricao(req);

        ResultadoCompeticao novo = new ResultadoCompeticao(
                competicao,
                req.modalidade().trim(),
                req.posicao(),
                req.pontuacao(),
                descricao);
        resultados.saveAndFlush(novo);
        return resposta(novo);
    }

    @Transactional
    public ResultadoCompeticaoResposta editar(
            Long usuarioId,
            Long eventoId,
            Long resultadoId,
            SalvarResultadoCompeticaoRequisicao req) {
        Usuario ator = eventos.buscarAtor(usuarioId);
        Evento evento = exigirPermissaoGestaoCompeticao(ator, eventoId);
        ResultadoCompeticao item = resultados.findByIdAndCompeticaoEventoId(resultadoId, evento.getId())
                .orElseThrow(() -> new NaoEncontradoException("Resultado não encontrado nesta competição."));
        String descricao = validarEExtrairDescricao(req);

        item.atualizar(req.modalidade().trim(), req.posicao(), req.pontuacao(), descricao);
        return resposta(item);
    }

    @Transactional
    public void remover(Long usuarioId, Long eventoId, Long resultadoId) {
        Usuario ator = eventos.buscarAtor(usuarioId);
        Evento evento = exigirPermissaoGestaoCompeticao(ator, eventoId);
        ResultadoCompeticao item = resultados.findByIdAndCompeticaoEventoId(resultadoId, evento.getId())
                .orElseThrow(() -> new NaoEncontradoException("Resultado não encontrado nesta competição."));
        resultados.delete(item);
    }

    private Evento exigirPermissaoGestaoCompeticao(Usuario ator, Long eventoId) {
        Evento evento = eventos.buscarEventoVisivel(ator, eventoId);
        exigirCompeticao(evento);
        if (!PoliticaEventos.ehGestaoSuperior(ator)) {
            throw new AcessoNegadoException("Apenas Capitão ou Gestor pode registrar ou alterar resultados.");
        }
        if (evento.isCancelado()) {
            throw new RegraDeNegocioException("Competições canceladas não aceitam registro de resultados.");
        }
        return evento;
    }

    private static void exigirCompeticao(Evento evento) {
        if (evento.getTipo() != TipoEvento.COMPETICAO) {
            throw new RegraDeNegocioException("Resultados estão disponíveis apenas para eventos do tipo COMPETICAO.");
        }
    }

    private static String validarEExtrairDescricao(SalvarResultadoCompeticaoRequisicao req) {
        if (req.posicao() != null && req.posicao() < 1) {
            throw new RegraDeNegocioException("A posição obtida deve ser maior ou igual a 1.");
        }
        if (req.pontuacao() != null && req.pontuacao().compareTo(BigDecimal.ZERO) < 0) {
            throw new RegraDeNegocioException("A pontuação não pode ser negativa.");
        }
        String descricao = EventoService.normalizarTexto(req.descricao());
        if (req.posicao() == null && req.pontuacao() == null && descricao == null) {
            throw new RegraDeNegocioException(
                    "Informe ao menos a posição, a pontuação ou uma descrição do resultado.");
        }
        return descricao;
    }

    private static ResultadoCompeticaoResposta resposta(ResultadoCompeticao r) {
        return new ResultadoCompeticaoResposta(
                r.getId(),
                r.getCompeticao().getEventoId(),
                r.getModalidade(),
                r.getPosicao(),
                r.getPontuacao(),
                r.getDescricao());
    }
}
