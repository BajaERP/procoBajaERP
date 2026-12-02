package com.procobajaerp.backend.pessoas.service;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.equipe.domain.Usuario;
import com.procobajaerp.backend.equipe.dto.Resumo;
import com.procobajaerp.backend.equipe.service.CatalogoEquipeService;
import com.procobajaerp.backend.pessoas.domain.DiarioAtividade;
import com.procobajaerp.backend.pessoas.domain.HistoricoDiarioAtividade;
import com.procobajaerp.backend.pessoas.domain.PoliticaPessoas;
import com.procobajaerp.backend.pessoas.domain.StatusDiario;
import com.procobajaerp.backend.pessoas.dto.AtualizarDiarioRequisicao;
import com.procobajaerp.backend.pessoas.dto.CriarDiarioRequisicao;
import com.procobajaerp.backend.pessoas.dto.DiarioAtividadeResposta;
import com.procobajaerp.backend.pessoas.dto.ItemHistoricoDiarioResposta;
import com.procobajaerp.backend.pessoas.dto.MotivoDiarioRequisicao;
import com.procobajaerp.backend.pessoas.dto.ValidarDiarioRequisicao;
import com.procobajaerp.backend.pessoas.repository.DiarioAtividadeRepository;
import com.procobajaerp.backend.pessoas.repository.HistoricoDiarioAtividadeRepository;
import com.procobajaerp.backend.shared.AcessoNegadoException;
import com.procobajaerp.backend.shared.CalendarioConfig;
import com.procobajaerp.backend.shared.ConflitoException;
import com.procobajaerp.backend.shared.NaoEncontradoException;
import com.procobajaerp.backend.shared.RegraDeNegocioException;

@Service
@Transactional
public class DiarioAtividadeService {

    private final DiarioAtividadeRepository diarios;
    private final HistoricoDiarioAtividadeRepository historicos;
    private final CatalogoEquipeService equipe;

    public DiarioAtividadeService(DiarioAtividadeRepository diarios,
            HistoricoDiarioAtividadeRepository historicos,
            CatalogoEquipeService equipe) {
        this.diarios = diarios;
        this.historicos = historicos;
        this.equipe = equipe;
    }

    @Transactional(readOnly = true)
    public List<DiarioAtividadeResposta> listar(Long atorId, Long usuarioId, StatusDiario status,
            LocalDate inicio, LocalDate fim) {
        Usuario ator = buscarAtorPermitido(atorId);
        boolean admin = PoliticaPessoas.administraPessoas(ator);
        if (!admin && usuarioId != null && !usuarioId.equals(ator.getId())) {
            throw new AcessoNegadoException("Você só pode consultar os seus próprios Diários de atividades.");
        }
        if (inicio != null && fim != null && inicio.isAfter(fim)) {
            throw new RegraDeNegocioException(
                    "A data inicial não pode ser posterior à data final.",
                    Map.of("codigo", "PERIODO_INVALIDO", "erros", Map.of("inicio", "Início maior que fim.")));
        }

        List<DiarioAtividade> filtrados = diarios.listarCompletos().stream()
                .filter(d -> {
                    boolean autor = d.getUsuario().getId().equals(ator.getId());
                    if (autor) {
                        return true;
                    }
                    return admin && d.getStatus() != StatusDiario.RASCUNHO;
                })
                .filter(d -> usuarioId == null || d.getUsuario().getId().equals(usuarioId))
                .filter(d -> status == null || d.getStatus() == status)
                .filter(d -> inicio == null || !d.getDataAtividade().isBefore(inicio))
                .filter(d -> fim == null || !d.getDataAtividade().isAfter(fim))
                .toList();

        Map<Long, List<HistoricoDiarioAtividade>> historicosPorDiario = carregarHistoricos(
                filtrados.stream().map(DiarioAtividade::getId).toList());

        return filtrados.stream()
                .map(d -> projetar(d, ator, historicosPorDiario.getOrDefault(d.getId(), List.of())))
                .toList();
    }

    @Transactional(readOnly = true)
    public DiarioAtividadeResposta buscar(Long atorId, Long id) {
        Usuario ator = buscarAtorPermitido(atorId);
        DiarioAtividade diario = buscarVisivel(ator, id);
        return projetar(diario, ator, historicos.listarDoDiario(id));
    }

    @Transactional(readOnly = true)
    public List<ItemHistoricoDiarioResposta> listarHistorico(Long atorId, Long id) {
        Usuario ator = buscarAtorPermitido(atorId);
        buscarVisivel(ator, id);
        return historicos.listarDoDiario(id).stream()
                .map(ItemHistoricoDiarioResposta::de)
                .toList();
    }

    public DiarioAtividadeResposta criar(Long atorId, CriarDiarioRequisicao dados) {
        Usuario ator = buscarAtorPermitido(atorId);
        LocalDate hoje = LocalDate.now(CalendarioConfig.FUSO_DA_EQUIPE);
        if (dados.dataAtividade().isAfter(hoje)) {
            throw new RegraDeNegocioException(
                    "Não é permitido criar Diário de atividades para data futura.",
                    Map.of("codigo", "DATA_FUTURA", "erros", Map.of("dataAtividade", "Data posterior a hoje.")));
        }
        if (diarios.existsByUsuarioIdAndDataAtividade(ator.getId(), dados.dataAtividade())) {
            throw new ConflitoException(
                    "Já existe um Diário de atividades registrado para este integrante nesta data.",
                    Map.of("codigo", "DIARIO_DUPLICADO"));
        }

        DiarioAtividade novo = new DiarioAtividade(
                ator,
                dados.dataAtividade(),
                dados.descricao().strip(),
                OffsetDateTime.now());
        diarios.saveAndFlush(novo);
        return projetar(novo, ator, List.of());
    }

    public DiarioAtividadeResposta atualizar(Long atorId, Long id, AtualizarDiarioRequisicao dados) {
        Usuario ator = buscarAtorPermitido(atorId);
        diarios.travar(id).orElseThrow(() -> new NaoEncontradoException("Diário de atividades não encontrado."));
        DiarioAtividade diario = diarios.buscarCompleto(id)
                .orElseThrow(() -> new NaoEncontradoException("Diário de atividades não encontrado."));

        if (!diario.getUsuario().getId().equals(ator.getId())) {
            throw new AcessoNegadoException("Somente o autor pode editar o texto do próprio Diário de atividades.");
        }
        if (diario.getStatus() != StatusDiario.RASCUNHO
                && diario.getStatus() != StatusDiario.DEVOLVIDO
                && diario.getStatus() != StatusDiario.REABERTO) {
            throw new ConflitoException(
                    "O Diário só pode ser editado enquanto estiver em Rascunho, Devolvido ou Reaberto.",
                    Map.of("codigo", "ESTADO_INCOMPATIVEL", "statusAtual", diario.getStatus().name()));
        }

        diario.atualizarDescricao(dados.descricao().strip());
        diarios.flush();
        return projetar(diario, ator, historicos.listarDoDiario(id));
    }

    public DiarioAtividadeResposta enviar(Long atorId, Long id) {
        Usuario ator = buscarAtorPermitido(atorId);
        diarios.travar(id).orElseThrow(() -> new NaoEncontradoException("Diário de atividades não encontrado."));
        DiarioAtividade diario = diarios.buscarCompleto(id)
                .orElseThrow(() -> new NaoEncontradoException("Diário de atividades não encontrado."));

        if (!diario.getUsuario().getId().equals(ator.getId())) {
            throw new AcessoNegadoException("Somente o autor pode enviar o próprio Diário de atividades.");
        }
        if (diario.getStatus() != StatusDiario.RASCUNHO
                && diario.getStatus() != StatusDiario.DEVOLVIDO
                && diario.getStatus() != StatusDiario.REABERTO) {
            throw new ConflitoException(
                    "Este Diário não está em estado que permita envio para Validação.",
                    Map.of("codigo", "ESTADO_INCOMPATIVEL", "statusAtual", diario.getStatus().name()));
        }

        StatusDiario statusAnterior = diario.getStatus();
        OffsetDateTime agora = OffsetDateTime.now();
        diario.enviar(agora);
        diarios.flush();
        historicos.saveAndFlush(new HistoricoDiarioAtividade(
                diario.getId(),
                ator,
                statusAnterior,
                StatusDiario.AGUARDANDO_VALIDACAO,
                diario.getDescricao(),
                null,
                agora));
        return projetar(diario, ator, historicos.listarDoDiario(id));
    }

    public DiarioAtividadeResposta validar(Long atorId, Long id, ValidarDiarioRequisicao dados) {
        Usuario ator = buscarAdmin(atorId, "Apenas Capitão ou Gestor pode validar Diários de atividades.");
        diarios.travar(id).orElseThrow(() -> new NaoEncontradoException("Diário de atividades não encontrado."));
        DiarioAtividade diario = diarios.buscarCompleto(id)
                .orElseThrow(() -> new NaoEncontradoException("Diário de atividades não encontrado."));

        if (diario.getStatus() == StatusDiario.RASCUNHO && !diario.getUsuario().getId().equals(ator.getId())) {
            throw new NaoEncontradoException("Diário de atividades não encontrado.");
        }
        if (diario.getStatus() != StatusDiario.AGUARDANDO_VALIDACAO) {
            throw new ConflitoException(
                    "Somente Diários aguardando Validação podem ser validados.",
                    Map.of("codigo", "ESTADO_INCOMPATIVEL", "statusAtual", diario.getStatus().name()));
        }

        String comentario = dados == null ? null : normalizar(dados.comentario());
        OffsetDateTime agora = OffsetDateTime.now();
        diario.validar(ator, agora, comentario);
        diarios.flush();
        historicos.saveAndFlush(new HistoricoDiarioAtividade(
                diario.getId(),
                ator,
                StatusDiario.AGUARDANDO_VALIDACAO,
                StatusDiario.VALIDADO,
                null,
                comentario,
                agora));
        return projetar(diario, ator, historicos.listarDoDiario(id));
    }

    public DiarioAtividadeResposta devolver(Long atorId, Long id, MotivoDiarioRequisicao dados) {
        Usuario ator = buscarAdmin(atorId, "Apenas Capitão ou Gestor pode devolver Diários de atividades.");
        diarios.travar(id).orElseThrow(() -> new NaoEncontradoException("Diário de atividades não encontrado."));
        DiarioAtividade diario = diarios.buscarCompleto(id)
                .orElseThrow(() -> new NaoEncontradoException("Diário de atividades não encontrado."));

        if (diario.getStatus() == StatusDiario.RASCUNHO && !diario.getUsuario().getId().equals(ator.getId())) {
            throw new NaoEncontradoException("Diário de atividades não encontrado.");
        }
        if (diario.getStatus() != StatusDiario.AGUARDANDO_VALIDACAO) {
            throw new ConflitoException(
                    "Somente Diários aguardando Validação podem ser devolvidos.",
                    Map.of("codigo", "ESTADO_INCOMPATIVEL", "statusAtual", diario.getStatus().name()));
        }

        String motivo = dados.motivo().strip();
        OffsetDateTime agora = OffsetDateTime.now();
        diario.devolver(motivo);
        diarios.flush();
        historicos.saveAndFlush(new HistoricoDiarioAtividade(
                diario.getId(),
                ator,
                StatusDiario.AGUARDANDO_VALIDACAO,
                StatusDiario.DEVOLVIDO,
                null,
                motivo,
                agora));
        return projetar(diario, ator, historicos.listarDoDiario(id));
    }

    public DiarioAtividadeResposta reabrir(Long atorId, Long id, MotivoDiarioRequisicao dados) {
        Usuario ator = buscarAdmin(atorId, "Apenas Capitão ou Gestor pode reabrir Diários validados.");
        diarios.travar(id).orElseThrow(() -> new NaoEncontradoException("Diário de atividades não encontrado."));
        DiarioAtividade diario = diarios.buscarCompleto(id)
                .orElseThrow(() -> new NaoEncontradoException("Diário de atividades não encontrado."));

        if (diario.getStatus() != StatusDiario.VALIDADO) {
            throw new ConflitoException(
                    "Somente Diários já validados podem ser reabertos.",
                    Map.of("codigo", "ESTADO_INCOMPATIVEL", "statusAtual", diario.getStatus().name()));
        }

        String motivo = dados.motivo().strip();
        OffsetDateTime agora = OffsetDateTime.now();
        diario.reabrir(motivo);
        diarios.flush();
        historicos.saveAndFlush(new HistoricoDiarioAtividade(
                diario.getId(),
                ator,
                StatusDiario.VALIDADO,
                StatusDiario.REABERTO,
                null,
                motivo,
                agora));
        return projetar(diario, ator, historicos.listarDoDiario(id));
    }

    private Usuario buscarAtorPermitido(Long atorId) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        if (!ator.isAtivo() || ator.getPerfil() == Perfil.ORIENTADOR) {
            throw new AcessoNegadoException("Você não possui acesso ao Diário de atividades.");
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

    private DiarioAtividade buscarVisivel(Usuario ator, Long id) {
        DiarioAtividade diario = diarios.buscarCompleto(id)
                .orElseThrow(() -> new NaoEncontradoException("Diário de atividades não encontrado."));
        boolean ehAutor = diario.getUsuario().getId().equals(ator.getId());
        if (ehAutor) {
            return diario;
        }
        if (diario.getStatus() == StatusDiario.RASCUNHO) {
            throw new NaoEncontradoException("Diário de atividades não encontrado.");
        }
        if (!PoliticaPessoas.administraPessoas(ator)) {
            throw new AcessoNegadoException("Você não possui acesso ao Diário de atividades de outro integrante.");
        }
        return diario;
    }

    private Map<Long, List<HistoricoDiarioAtividade>> carregarHistoricos(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return historicos.listarDosDiarios(ids).stream()
                .collect(Collectors.groupingBy(HistoricoDiarioAtividade::getDiarioId));
    }

    private static DiarioAtividadeResposta projetar(DiarioAtividade diario, Usuario ator,
            List<HistoricoDiarioAtividade> eventos) {
        String ultimaVersaoEnviada = null;
        String motivoUltimaDevolucao = null;
        String motivoUltimaReabertura = null;
        for (HistoricoDiarioAtividade h : eventos) {
            if (h.getStatusNovo() == StatusDiario.AGUARDANDO_VALIDACAO && h.getDescricaoAnterior() != null) {
                ultimaVersaoEnviada = h.getDescricaoAnterior();
            } else if (h.getStatusNovo() == StatusDiario.DEVOLVIDO) {
                motivoUltimaDevolucao = h.getMotivo();
            } else if (h.getStatusNovo() == StatusDiario.REABERTO) {
                motivoUltimaReabertura = h.getMotivo();
            }
        }
        boolean ehAutor = diario.getUsuario().getId().equals(ator.getId());
        // Rascunhos pós-devolução ou reabertura pertencem somente ao autor até novo envio explícito.
        String descricaoVisivel = ehAutor ? diario.getDescricao() : ultimaVersaoEnviada;
        return new DiarioAtividadeResposta(
                diario.getId(),
                Resumo.de(diario.getUsuario()),
                diario.getDataAtividade(),
                diario.getStatus(),
                descricaoVisivel,
                ultimaVersaoEnviada,
                motivoUltimaDevolucao,
                motivoUltimaReabertura,
                diario.getObservacaoValidacao(),
                diario.getRegistradoEm(),
                diario.getEnviadoEm(),
                diario.getValidadoPor() == null ? null : Resumo.de(diario.getValidadoPor()),
                diario.getValidadoEm());
    }

    private static String normalizar(String texto) {
        if (texto == null) {
            return null;
        }
        String limpo = texto.strip();
        return limpo.isEmpty() ? null : limpo;
    }
}
