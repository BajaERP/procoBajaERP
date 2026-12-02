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
import com.procobajaerp.backend.pessoas.domain.NivelRegistroPessoas;
import com.procobajaerp.backend.pessoas.domain.PoliticaPessoas;
import com.procobajaerp.backend.pessoas.domain.RegistroDisciplinar;
import com.procobajaerp.backend.pessoas.domain.TipoRegistroPessoas;
import com.procobajaerp.backend.pessoas.dto.CriarRegistroDisciplinarRequisicao;
import com.procobajaerp.backend.pessoas.dto.EncerrarOcorrenciaRequisicao;
import com.procobajaerp.backend.pessoas.dto.OcorrenciaEncaminhadaResposta;
import com.procobajaerp.backend.pessoas.dto.OcorrenciaResposta;
import com.procobajaerp.backend.pessoas.repository.RegistroDisciplinarRepository;
import com.procobajaerp.backend.shared.AcessoNegadoException;
import com.procobajaerp.backend.shared.CalendarioConfig;
import com.procobajaerp.backend.shared.ConflitoException;
import com.procobajaerp.backend.shared.NaoEncontradoException;
import com.procobajaerp.backend.shared.RegraDeNegocioException;

@Service
@Transactional
public class OcorrenciaService {

    private final RegistroDisciplinarRepository registros;
    private final CatalogoEquipeService equipe;

    public OcorrenciaService(RegistroDisciplinarRepository registros, CatalogoEquipeService equipe) {
        this.registros = registros;
        this.equipe = equipe;
    }

    public OcorrenciaEncaminhadaResposta encaminhar(Long atorId, CriarRegistroDisciplinarRequisicao dados) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        if (!ator.isAtivo() || ator.getPerfil() == Perfil.ORIENTADOR || ator.getPerfil() == Perfil.MEMBRO) {
            throw new AcessoNegadoException("Apenas Líder ativo, Capitão ou Gestor pode encaminhar Ocorrências.");
        }

        LocalDate hoje = LocalDate.now(CalendarioConfig.FUSO_DA_EQUIPE);
        if (dados.dataOcorrencia().isAfter(hoje)) {
            throw new RegraDeNegocioException(
                    "Não é permitido encaminhar Ocorrência com data futura.",
                    Map.of("codigo", "DATA_FUTURA", "erros", Map.of("dataOcorrencia", "Data posterior a hoje.")));
        }

        Usuario alvo = equipe.buscarUsuarioCompleto(dados.usuarioId());
        if (alvo.getPerfil() == Perfil.ORIENTADOR) {
            throw new RegraDeNegocioException(
                    "Não é possível registrar Ocorrência disciplinar para Orientador.",
                    Map.of("codigo", "INTEGRANTE_INVALIDO"));
        }

        boolean admin = PoliticaPessoas.administraPessoas(ator);
        if (!admin && !PoliticaPessoas.pertenceAoSubsistema(ator, alvo.getSubsistema())) {
            throw new AcessoNegadoException(
                    "Líder só pode encaminhar Ocorrências de integrantes do próprio Subsistema ativo.");
        }

        RegistroDisciplinar nova = new RegistroDisciplinar(
                alvo,
                alvo.getSubsistema(),
                ator,
                TipoRegistroPessoas.OCORRENCIA,
                NivelRegistroPessoas.ADMIN_CONFIDENCIAL,
                dados.descricao().strip(),
                dados.dataOcorrencia(),
                OffsetDateTime.now(),
                null);
        registros.saveAndFlush(nova);
        return OcorrenciaEncaminhadaResposta.de(nova);
    }

    @Transactional(readOnly = true)
    public List<OcorrenciaResposta> listar(Long atorId, Long usuarioId, Boolean encerrada) {
        buscarAdmin(atorId);
        return registros.listarCompletosPorTipo(TipoRegistroPessoas.OCORRENCIA).stream()
                .filter(r -> usuarioId == null || r.getUsuario().getId().equals(usuarioId))
                .filter(r -> encerrada == null || (r.getEncerradoEm() != null) == encerrada)
                .map(OcorrenciaResposta::de)
                .toList();
    }

    @Transactional(readOnly = true)
    public OcorrenciaResposta buscar(Long atorId, Long id) {
        buscarAdmin(atorId);
        RegistroDisciplinar ocorrencia = registros.buscarCompletoPorIdETipo(id, TipoRegistroPessoas.OCORRENCIA)
                .orElseThrow(() -> new NaoEncontradoException("Ocorrência não encontrada."));
        return OcorrenciaResposta.de(ocorrencia);
    }

    public OcorrenciaResposta encerrar(Long atorId, Long id, EncerrarOcorrenciaRequisicao dados) {
        Usuario ator = buscarAdmin(atorId);
        registros.travarPorIdETipo(id, TipoRegistroPessoas.OCORRENCIA)
                .orElseThrow(() -> new NaoEncontradoException("Ocorrência não encontrada."));
        RegistroDisciplinar ocorrencia = registros.buscarCompletoPorIdETipo(id, TipoRegistroPessoas.OCORRENCIA)
                .orElseThrow(() -> new NaoEncontradoException("Ocorrência não encontrada."));

        if (ocorrencia.getEncerradoEm() != null) {
            throw new ConflitoException(
                    "Esta Ocorrência já foi encerrada.",
                    Map.of("codigo", "OCORRENCIA_JA_ENCERRADA"));
        }

        ocorrencia.encerrarOcorrencia(ator, OffsetDateTime.now(), dados.motivo().strip());
        registros.flush();
        return OcorrenciaResposta.de(ocorrencia);
    }

    private Usuario buscarAdmin(Long atorId) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        if (!PoliticaPessoas.administraPessoas(ator)) {
            throw new AcessoNegadoException(
                    "Apenas Capitão e Gestores têm acesso confidencial às Ocorrências.");
        }
        return ator;
    }
}
