package com.procobajaerp.backend.pessoas.service;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.equipe.domain.Usuario;
import com.procobajaerp.backend.equipe.service.CatalogoEquipeService;
import com.procobajaerp.backend.pessoas.domain.HistoricoObservacao;
import com.procobajaerp.backend.pessoas.domain.NivelRegistroPessoas;
import com.procobajaerp.backend.pessoas.domain.PoliticaPessoas;
import com.procobajaerp.backend.pessoas.domain.RegistroDisciplinar;
import com.procobajaerp.backend.pessoas.domain.TipoRegistroPessoas;
import com.procobajaerp.backend.pessoas.dto.AtualizarObservacaoRequisicao;
import com.procobajaerp.backend.pessoas.dto.CriarRegistroDisciplinarRequisicao;
import com.procobajaerp.backend.pessoas.dto.ItemHistoricoObservacaoResposta;
import com.procobajaerp.backend.pessoas.dto.ObservacaoResposta;
import com.procobajaerp.backend.pessoas.repository.HistoricoObservacaoRepository;
import com.procobajaerp.backend.pessoas.repository.RegistroDisciplinarRepository;
import com.procobajaerp.backend.shared.AcessoNegadoException;
import com.procobajaerp.backend.shared.CalendarioConfig;
import com.procobajaerp.backend.shared.NaoEncontradoException;
import com.procobajaerp.backend.shared.RegraDeNegocioException;

@Service
@Transactional
public class ObservacaoService {

    private final RegistroDisciplinarRepository registros;
    private final HistoricoObservacaoRepository historicos;
    private final CatalogoEquipeService equipe;

    public ObservacaoService(RegistroDisciplinarRepository registros,
            HistoricoObservacaoRepository historicos,
            CatalogoEquipeService equipe) {
        this.registros = registros;
        this.historicos = historicos;
        this.equipe = equipe;
    }

    @Transactional(readOnly = true)
    public List<ObservacaoResposta> listar(Long atorId, Long usuarioId, Long subsistemaId) {
        Usuario ator = buscarAtorPermitido(atorId);
        if (ator.getPerfil() == Perfil.MEMBRO) {
            if ((usuarioId != null && !usuarioId.equals(ator.getId())) || subsistemaId != null) {
                throw new AcessoNegadoException("Você só pode consultar Observações que citam você.");
            }
        }
        if (ator.getPerfil() == Perfil.LIDER && subsistemaId != null
                && (ator.getSubsistema() == null || !ator.getSubsistema().isAtivo()
                        || !subsistemaId.equals(ator.getSubsistema().getId()))) {
            throw new AcessoNegadoException("Líder só pode consultar Observações do próprio Subsistema ativo.");
        }

        return registros.listarCompletosPorTipo(TipoRegistroPessoas.OBSERVACAO).stream()
                .filter(r -> podeConsultar(ator, r))
                .filter(r -> usuarioId == null || r.getUsuario().getId().equals(usuarioId))
                .filter(r -> subsistemaId == null
                        || (r.getSubsistema() != null && r.getSubsistema().getId().equals(subsistemaId)))
                .map(ObservacaoResposta::de)
                .toList();
    }

    @Transactional(readOnly = true)
    public ObservacaoResposta buscar(Long atorId, Long id) {
        Usuario ator = buscarAtorPermitido(atorId);
        RegistroDisciplinar observacao = buscarVisivel(ator, id);
        return ObservacaoResposta.de(observacao);
    }

    @Transactional(readOnly = true)
    public List<ItemHistoricoObservacaoResposta> listarHistorico(Long atorId, Long id) {
        Usuario ator = buscarAtorPermitido(atorId);
        buscarVisivel(ator, id);
        return historicos.listarDoRegistro(id).stream()
                .map(ItemHistoricoObservacaoResposta::de)
                .toList();
    }

    public ObservacaoResposta criar(Long atorId, CriarRegistroDisciplinarRequisicao dados) {
        Usuario ator = buscarAtorPermitido(atorId);
        boolean admin = PoliticaPessoas.administraPessoas(ator);
        if (!admin && ator.getPerfil() != Perfil.LIDER) {
            throw new AcessoNegadoException("Apenas Capitão, Gestor ou Líder ativo pode publicar Observações.");
        }

        LocalDate hoje = LocalDate.now(CalendarioConfig.FUSO_DA_EQUIPE);
        if (dados.dataOcorrencia().isAfter(hoje)) {
            throw new RegraDeNegocioException(
                    "Não é permitido publicar Observação com data futura.",
                    Map.of("codigo", "DATA_FUTURA", "erros", Map.of("dataOcorrencia", "Data posterior a hoje.")));
        }

        Usuario alvo = equipe.buscarUsuarioCompleto(dados.usuarioId());
        if (alvo.getPerfil() == Perfil.ORIENTADOR) {
            throw new RegraDeNegocioException(
                    "Não é possível registrar Observação cotidiana para Orientador.",
                    Map.of("codigo", "INTEGRANTE_INVALIDO"));
        }
        if (!admin && !PoliticaPessoas.pertenceAoSubsistema(ator, alvo.getSubsistema())) {
            throw new AcessoNegadoException(
                    "Líder só pode publicar Observações para integrantes do próprio Subsistema ativo.");
        }

        RegistroDisciplinar nova = new RegistroDisciplinar(
                alvo,
                alvo.getSubsistema(),
                ator,
                TipoRegistroPessoas.OBSERVACAO,
                NivelRegistroPessoas.COTIDIANA,
                dados.descricao().strip(),
                dados.dataOcorrencia(),
                OffsetDateTime.now(),
                null);
        registros.saveAndFlush(nova);
        return ObservacaoResposta.de(nova);
    }

    public ObservacaoResposta corrigir(Long atorId, Long id, AtualizarObservacaoRequisicao dados) {
        Usuario ator = buscarAtorPermitido(atorId);
        registros.travarPorIdETipo(id, TipoRegistroPessoas.OBSERVACAO)
                .orElseThrow(() -> new NaoEncontradoException("Observação não encontrada."));
        RegistroDisciplinar observacao = registros.buscarCompletoPorIdETipo(id, TipoRegistroPessoas.OBSERVACAO)
                .orElseThrow(() -> new NaoEncontradoException("Observação não encontrada."));

        if (!podeCorrigir(ator, observacao)) {
            throw new AcessoNegadoException(
                    "Você não possui permissão para corrigir esta Observação no Subsistema de referência.");
        }

        String anterior = observacao.getDescricao();
        OffsetDateTime agora = OffsetDateTime.now();
        observacao.atualizarDescricao(dados.descricao().strip());
        registros.flush();
        historicos.saveAndFlush(new HistoricoObservacao(
                observacao.getId(),
                ator,
                anterior,
                dados.motivo().strip(),
                agora));
        return ObservacaoResposta.de(observacao);
    }

    private Usuario buscarAtorPermitido(Long atorId) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        if (!ator.isAtivo() || ator.getPerfil() == Perfil.ORIENTADOR) {
            throw new AcessoNegadoException("Você não possui acesso às Observações.");
        }
        return ator;
    }

    private RegistroDisciplinar buscarVisivel(Usuario ator, Long id) {
        RegistroDisciplinar observacao = registros.buscarCompletoPorIdETipo(id, TipoRegistroPessoas.OBSERVACAO)
                .orElseThrow(() -> new NaoEncontradoException("Observação não encontrada."));
        if (!podeConsultar(ator, observacao)) {
            throw new NaoEncontradoException("Observação não encontrada.");
        }
        return observacao;
    }

    private static boolean podeConsultar(Usuario ator, RegistroDisciplinar r) {
        if (PoliticaPessoas.administraPessoas(ator)) {
            return true;
        }
        if (r.getUsuario().getId().equals(ator.getId())) {
            return true;
        }
        return PoliticaPessoas.pertenceAoSubsistema(ator, r.getSubsistema());
    }

    private static boolean podeCorrigir(Usuario ator, RegistroDisciplinar r) {
        if (PoliticaPessoas.administraPessoas(ator)) {
            return true;
        }
        return r.getRegistradoPor().getId().equals(ator.getId())
                && PoliticaPessoas.pertenceAoSubsistema(ator, r.getSubsistema());
    }
}
