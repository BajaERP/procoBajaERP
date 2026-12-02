package com.procobajaerp.backend.pessoas.service;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import com.procobajaerp.backend.auditoria.domain.RegistroDeAuditoria;
import com.procobajaerp.backend.auditoria.repository.RegistroDeAuditoriaRepository;
import com.procobajaerp.backend.auditoria.service.AuditoriaService;
import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.equipe.domain.Usuario;
import com.procobajaerp.backend.equipe.service.CatalogoEquipeService;
import com.procobajaerp.backend.pessoas.domain.NivelRegistroPessoas;
import com.procobajaerp.backend.pessoas.domain.PoliticaPessoas;
import com.procobajaerp.backend.pessoas.domain.RegistroDisciplinar;
import com.procobajaerp.backend.pessoas.domain.SituacaoAdvertencia;
import com.procobajaerp.backend.pessoas.domain.TipoRegistroPessoas;
import com.procobajaerp.backend.pessoas.dto.AdvertenciaResposta;
import com.procobajaerp.backend.pessoas.dto.ComunicarAdvertenciaRequisicao;
import com.procobajaerp.backend.pessoas.dto.EmitirAdvertenciaRequisicao;
import com.procobajaerp.backend.pessoas.dto.RevogarAdvertenciaRequisicao;
import com.procobajaerp.backend.pessoas.repository.RegistroDisciplinarRepository;
import com.procobajaerp.backend.shared.AcessoNegadoException;
import com.procobajaerp.backend.shared.CalendarioConfig;
import com.procobajaerp.backend.shared.ConflitoException;
import com.procobajaerp.backend.shared.NaoEncontradoException;
import com.procobajaerp.backend.shared.RegraDeNegocioException;

@Service
@Transactional
public class AdvertenciaService {

    private static final String ENTIDADE_AUDITORIA = "ADVERTENCIA";
    private static final String ACAO_EMITIDA = "ADVERTENCIA_EMITIDA";

    private final RegistroDisciplinarRepository registros;
    private final RegistroDeAuditoriaRepository auditoriaRepo;
    private final AuditoriaService auditoria;
    private final CatalogoEquipeService equipe;
    private final JsonMapper json;

    public AdvertenciaService(RegistroDisciplinarRepository registros,
            RegistroDeAuditoriaRepository auditoriaRepo,
            AuditoriaService auditoria,
            CatalogoEquipeService equipe,
            JsonMapper json) {
        this.registros = registros;
        this.auditoriaRepo = auditoriaRepo;
        this.auditoria = auditoria;
        this.equipe = equipe;
        this.json = json;
    }

    @Transactional(readOnly = true)
    public List<AdvertenciaResposta> listar(Long atorId, Long usuarioId, SituacaoAdvertencia situacao) {
        Usuario ator = buscarAtorPermitido(atorId);
        boolean admin = PoliticaPessoas.administraPessoas(ator);
        if (!admin && usuarioId != null && !usuarioId.equals(ator.getId())) {
            throw new AcessoNegadoException("Você só pode consultar as suas próprias Advertências comunicadas.");
        }

        List<RegistroDisciplinar> filtradas = registros.listarCompletosPorTipo(TipoRegistroPessoas.ADVERTENCIA).stream()
                .filter(r -> admin || (r.getUsuario().getId().equals(ator.getId()) && r.getComunicadoEm() != null))
                .filter(r -> usuarioId == null || r.getUsuario().getId().equals(usuarioId))
                .filter(r -> situacao == null || AdvertenciaResposta.situacaoDe(r) == situacao)
                .toList();

        Map<Long, String> notasPorId = admin
                ? carregarNotasInternas(filtradas.stream().map(RegistroDisciplinar::getId).toList())
                : Map.of();

        return filtradas.stream()
                .map(r -> AdvertenciaResposta.de(r, admin, admin ? notasPorId.get(r.getId()) : null))
                .toList();
    }

    @Transactional(readOnly = true)
    public AdvertenciaResposta buscar(Long atorId, Long id) {
        Usuario ator = buscarAtorPermitido(atorId);
        boolean admin = PoliticaPessoas.administraPessoas(ator);
        RegistroDisciplinar adv = registros.buscarCompletoPorIdETipo(id, TipoRegistroPessoas.ADVERTENCIA)
                .orElseThrow(() -> new NaoEncontradoException("Advertência não encontrada."));

        if (!admin && (!adv.getUsuario().getId().equals(ator.getId()) || adv.getComunicadoEm() == null)) {
            throw new NaoEncontradoException("Advertência não encontrada.");
        }

        String notas = admin ? carregarNotasInternas(List.of(id)).get(id) : null;
        return AdvertenciaResposta.de(adv, admin, notas);
    }

    public AdvertenciaResposta emitir(Long atorId, EmitirAdvertenciaRequisicao dados) {
        Usuario ator = buscarAdmin(atorId, "Apenas Capitão ou Gestor pode emitir Advertências.");
        LocalDate hoje = LocalDate.now(CalendarioConfig.FUSO_DA_EQUIPE);
        if (dados.dataOcorrencia().isAfter(hoje)) {
            throw new RegraDeNegocioException(
                    "Não é permitido emitir Advertência com data futura.",
                    Map.of("codigo", "DATA_FUTURA", "erros", Map.of("dataOcorrencia", "Data posterior a hoje.")));
        }

        Usuario alvo = equipe.buscarUsuarioCompleto(dados.usuarioId());
        if (alvo.getPerfil() == Perfil.ORIENTADOR) {
            throw new RegraDeNegocioException(
                    "Não é possível emitir Advertência disciplinar para Orientador.",
                    Map.of("codigo", "INTEGRANTE_INVALIDO"));
        }

        if (dados.ocorrenciaOrigemId() != null) {
            RegistroDisciplinar origem = registros.buscarCompletoPorIdETipo(
                    dados.ocorrenciaOrigemId(), TipoRegistroPessoas.OCORRENCIA)
                    .orElseThrow(() -> new NaoEncontradoException("Ocorrência de origem não encontrada."));
            if (!origem.getUsuario().getId().equals(alvo.getId())) {
                throw new RegraDeNegocioException(
                        "A Ocorrência informada não pertence ao destinatário da Advertência.",
                        Map.of("codigo", "OCORRENCIA_OUTRO_INTEGRANTE"));
            }
        }

        RegistroDisciplinar adv = new RegistroDisciplinar(
                alvo,
                alvo.getSubsistema(),
                ator,
                TipoRegistroPessoas.ADVERTENCIA,
                NivelRegistroPessoas.ADMIN_CONFIDENCIAL,
                dados.motivoFormal().strip(),
                dados.dataOcorrencia(),
                OffsetDateTime.now(),
                dados.ocorrenciaOrigemId());
        registros.saveAndFlush(adv);

        String notas = normalizar(dados.notasInternas());
        auditoria.registrar(
                ator.getId(),
                ENTIDADE_AUDITORIA,
                adv.getId(),
                ACAO_EMITIDA,
                AuditoriaService.detalhes(
                        "destinatarioId", alvo.getId(),
                        "ocorrenciaOrigemId", dados.ocorrenciaOrigemId(),
                        "notasInternas", notas));
        return AdvertenciaResposta.de(adv, true, notas);
    }

    public AdvertenciaResposta comunicar(Long atorId, Long id, ComunicarAdvertenciaRequisicao dados) {
        Usuario ator = buscarAdmin(atorId, "Apenas Capitão ou Gestor pode comunicar Advertências.");
        registros.travarPorIdETipo(id, TipoRegistroPessoas.ADVERTENCIA)
                .orElseThrow(() -> new NaoEncontradoException("Advertência não encontrada."));
        RegistroDisciplinar adv = registros.buscarCompletoPorIdETipo(id, TipoRegistroPessoas.ADVERTENCIA)
                .orElseThrow(() -> new NaoEncontradoException("Advertência não encontrada."));

        if (adv.getComunicadoEm() != null) {
            throw new ConflitoException(
                    "Esta Advertência já foi comunicada ao destinatário e seu texto formal é imutável.",
                    Map.of("codigo", "ADVERTENCIA_JA_COMUNICADA",
                            "statusAtual", AdvertenciaResposta.situacaoDe(adv).name()));
        }

        adv.comunicarAdvertencia(ator, OffsetDateTime.now(), dados.textoFormal().strip());
        registros.flush();
        auditoria.registrar(ator.getId(), ENTIDADE_AUDITORIA, adv.getId(), "ADVERTENCIA_COMUNICADA", Map.of());
        String notas = carregarNotasInternas(List.of(id)).get(id);
        return AdvertenciaResposta.de(adv, true, notas);
    }

    public AdvertenciaResposta registrarCiencia(Long atorId, Long id) {
        Usuario ator = buscarAtorPermitido(atorId);
        registros.travarPorIdETipo(id, TipoRegistroPessoas.ADVERTENCIA)
                .orElseThrow(() -> new NaoEncontradoException("Advertência não encontrada."));
        RegistroDisciplinar adv = registros.buscarCompletoPorIdETipo(id, TipoRegistroPessoas.ADVERTENCIA)
                .orElseThrow(() -> new NaoEncontradoException("Advertência não encontrada."));

        if (!adv.getUsuario().getId().equals(ator.getId())) {
            if (!PoliticaPessoas.administraPessoas(ator) && adv.getComunicadoEm() == null) {
                throw new NaoEncontradoException("Advertência não encontrada.");
            }
            throw new AcessoNegadoException("Somente o destinatário pode confirmar ciência da Advertência.");
        }
        if (adv.getComunicadoEm() == null) {
            throw new NaoEncontradoException("Advertência não encontrada.");
        }
        if (adv.getRevogadoEm() != null) {
            throw new ConflitoException(
                    "Não é possível registrar ciência em Advertência revogada.",
                    Map.of("codigo", "ESTADO_INCOMPATIVEL", "statusAtual", SituacaoAdvertencia.REVOGADA.name()));
        }
        if (adv.getCienciaEm() != null) {
            throw new ConflitoException(
                    "A ciência desta Advertência já foi registrada.",
                    Map.of("codigo", "CIENCIA_JA_REGISTRADA", "statusAtual", SituacaoAdvertencia.CIENTE.name()));
        }

        OffsetDateTime agora = OffsetDateTime.now();
        if (agora.isBefore(adv.getComunicadoEm())) {
            agora = adv.getComunicadoEm();
        }
        adv.registrarCiencia(agora);
        registros.flush();
        auditoria.registrar(ator.getId(), ENTIDADE_AUDITORIA, adv.getId(), "ADVERTENCIA_CIENCIA", Map.of());
        // Nunca expõe notas internas ou ocorrência de origem ao destinatário.
        return AdvertenciaResposta.de(adv, false, null);
    }

    public AdvertenciaResposta revogar(Long atorId, Long id, RevogarAdvertenciaRequisicao dados) {
        Usuario ator = buscarAdmin(atorId, "Apenas Capitão ou Gestor pode revogar Advertências.");
        registros.travarPorIdETipo(id, TipoRegistroPessoas.ADVERTENCIA)
                .orElseThrow(() -> new NaoEncontradoException("Advertência não encontrada."));
        RegistroDisciplinar adv = registros.buscarCompletoPorIdETipo(id, TipoRegistroPessoas.ADVERTENCIA)
                .orElseThrow(() -> new NaoEncontradoException("Advertência não encontrada."));

        if (adv.getComunicadoEm() == null) {
            throw new ConflitoException(
                    "Somente Advertências já comunicadas podem ser revogadas.",
                    Map.of("codigo", "ADVERTENCIA_NAO_COMUNICADA",
                            "statusAtual", SituacaoAdvertencia.RASCUNHO_EMITIDA.name()));
        }
        if (adv.getRevogadoEm() != null) {
            throw new ConflitoException(
                    "Esta Advertência já foi revogada.",
                    Map.of("codigo", "ADVERTENCIA_JA_REVOGADA",
                            "statusAtual", SituacaoAdvertencia.REVOGADA.name()));
        }

        OffsetDateTime agora = OffsetDateTime.now();
        if (agora.isBefore(adv.getComunicadoEm())) {
            agora = adv.getComunicadoEm();
        }
        String motivo = dados.motivo().strip();
        adv.revogarAdvertencia(ator, agora, motivo);
        registros.flush();
        auditoria.registrar(ator.getId(), ENTIDADE_AUDITORIA, adv.getId(), "ADVERTENCIA_REVOGADA",
                AuditoriaService.detalhes("motivo", motivo));
        String notas = carregarNotasInternas(List.of(id)).get(id);
        return AdvertenciaResposta.de(adv, true, notas);
    }

    private Usuario buscarAtorPermitido(Long atorId) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        if (!ator.isAtivo() || ator.getPerfil() == Perfil.ORIENTADOR) {
            throw new AcessoNegadoException("Você não possui acesso às Advertências.");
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

    private Map<Long, String> carregarNotasInternas(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        List<RegistroDeAuditoria> logs = auditoriaRepo.listarDaEntidadeERegistros(ENTIDADE_AUDITORIA, ids);
        Map<Long, String> resultado = new HashMap<>();
        for (RegistroDeAuditoria log : logs) {
            if (!ACAO_EMITIDA.equals(log.getAcao()) || log.getDetalhesJson() == null) {
                continue;
            }
            Map<String, Object> detalhes = json.readValue(
                    log.getDetalhesJson(), new TypeReference<Map<String, Object>>() {
                    });
            Object notas = detalhes.get("notasInternas");
            if (notas != null) {
                resultado.put(log.getRegistroId(), String.valueOf(notas));
            }
        }
        return resultado;
    }

    private static String normalizar(String texto) {
        if (texto == null) {
            return null;
        }
        String limpo = texto.strip();
        return limpo.isEmpty() ? null : limpo;
    }
}
