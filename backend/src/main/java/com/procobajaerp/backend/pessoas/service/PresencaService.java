package com.procobajaerp.backend.pessoas.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.procobajaerp.backend.auditoria.domain.RegistroDeAuditoria;
import com.procobajaerp.backend.auditoria.repository.RegistroDeAuditoriaRepository;
import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.equipe.domain.Subsistema;
import com.procobajaerp.backend.equipe.domain.Usuario;
import com.procobajaerp.backend.equipe.dto.Resumo;
import com.procobajaerp.backend.equipe.service.CatalogoEquipeService;
import com.procobajaerp.backend.pessoas.domain.HistoricoRegistroPresenca;
import com.procobajaerp.backend.pessoas.domain.ParticipacaoEvento;
import com.procobajaerp.backend.pessoas.domain.PoliticaPessoas;
import com.procobajaerp.backend.pessoas.domain.RegistroPresenca;
import com.procobajaerp.backend.pessoas.domain.SituacaoParticipacao;
import com.procobajaerp.backend.pessoas.domain.SituacaoPresenca;
import com.procobajaerp.backend.pessoas.dto.ConfirmarVinculoPresencaRequisicao;
import com.procobajaerp.backend.pessoas.dto.CorrigirPresencaValidadaRequisicao;
import com.procobajaerp.backend.pessoas.dto.EditarPresencaRequisicao;
import com.procobajaerp.backend.pessoas.dto.IndicadoresPresencaResposta;
import com.procobajaerp.backend.pessoas.dto.IndicadoresPresencaResposta.IndicadorAgregado;
import com.procobajaerp.backend.pessoas.dto.IndicadoresPresencaResposta.IndicadorIntegrante;
import com.procobajaerp.backend.pessoas.dto.IndicadoresPresencaResposta.IndicadorSubsistema;
import com.procobajaerp.backend.pessoas.dto.ItemHistoricoPresencaResposta;
import com.procobajaerp.backend.pessoas.dto.OpcoesPessoasResposta;
import com.procobajaerp.backend.pessoas.dto.OpcoesPessoasResposta.CapacidadesModuloPessoas;
import com.procobajaerp.backend.pessoas.dto.OpcoesPessoasResposta.IntegranteOpcao;
import com.procobajaerp.backend.pessoas.dto.OpcoesPessoasResposta.SubsistemaPessoasResumo;
import com.procobajaerp.backend.pessoas.dto.RegistrarChamadaLoteRequisicao;
import com.procobajaerp.backend.pessoas.dto.RegistrarChamadaLoteRequisicao.ItemChamadaRequisicao;
import com.procobajaerp.backend.pessoas.dto.RegistroPresencaResposta;
import com.procobajaerp.backend.pessoas.dto.ValidarPresencasRequisicao;
import com.procobajaerp.backend.pessoas.repository.HistoricoRegistroPresencaRepository;
import com.procobajaerp.backend.pessoas.repository.ParticipacaoEventoRepository;
import com.procobajaerp.backend.pessoas.repository.RegistroPresencaRepository;
import com.procobajaerp.backend.pessoas.service.ContextoEventoLeituraService.EventoIndicadorInfo;
import com.procobajaerp.backend.shared.AcessoNegadoException;
import com.procobajaerp.backend.shared.CalendarioConfig;
import com.procobajaerp.backend.shared.ConflitoException;
import com.procobajaerp.backend.shared.NaoEncontradoException;
import com.procobajaerp.backend.shared.RegraDeNegocioException;

import tools.jackson.databind.json.JsonMapper;

/** Gestão da chamada de turno, edição pré-validação e vínculos históricos (#74). */
@Service
@Transactional
public class PresencaService {

    private static final String TURNO_PADRAO = "NOITE";
    private static final Comparator<Subsistema> POR_NOME_SUBSISTEMA = Comparator
            .comparing(Subsistema::getNome, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(Subsistema::getId);

    private final RegistroPresencaRepository registros;
    private final HistoricoRegistroPresencaRepository historicos;
    private final ParticipacaoEventoRepository participacoes;
    private final ContextoEventoLeituraService contextoEventos;
    private final RegistroDeAuditoriaRepository auditorias;
    private final CatalogoEquipeService equipe;
    private final JsonMapper json;
    private final Clock relogio;

    public PresencaService(RegistroPresencaRepository registros,
            HistoricoRegistroPresencaRepository historicos,
            ParticipacaoEventoRepository participacoes,
            ContextoEventoLeituraService contextoEventos,
            RegistroDeAuditoriaRepository auditorias,
            CatalogoEquipeService equipe,
            JsonMapper json,
            Clock relogio) {
        this.registros = registros;
        this.historicos = historicos;
        this.participacoes = participacoes;
        this.contextoEventos = contextoEventos;
        this.auditorias = auditorias;
        this.equipe = equipe;
        this.json = json;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public OpcoesPessoasResposta opcoes(Long atorId) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        boolean admin = PoliticaPessoas.administraPessoas(ator);
        boolean podeChamada = PoliticaPessoas.podeRegistrarChamada(ator);
        boolean naoOrientador = ator.isAtivo() && ator.getPerfil() != Perfil.ORIENTADOR;

        List<Subsistema> todosSubs = equipe.listarSubsistemas().stream().sorted(POR_NOME_SUBSISTEMA).toList();
        List<SubsistemaPessoasResumo> subsResumo = todosSubs.stream()
                .filter(s -> admin || s.isAtivo())
                .map(s -> new SubsistemaPessoasResumo(s.getId(), s.getNome(), s.isAtivo()))
                .toList();

        List<IntegranteOpcao> integrantes = equipe.listarUsuariosCompletos().stream()
                .filter(u -> {
                    if (admin) {
                        return u.getPerfil() != Perfil.ORIENTADOR;
                    }
                    if (ator.getPerfil() == Perfil.LIDER && ator.getSubsistema() != null) {
                        return u.getSubsistema() != null
                                && u.getSubsistema().getId().equals(ator.getSubsistema().getId());
                    }
                    return u.getId().equals(ator.getId());
                })
                .sorted(Comparator.comparing(Usuario::getNome, String.CASE_INSENSITIVE_ORDER))
                .map(u -> new IntegranteOpcao(
                        u.getId(),
                        u.getNome(),
                        u.getPerfil(),
                        u.isAtivo(),
                        u.getSubsistema() == null ? null : Resumo.de(u.getSubsistema())))
                .toList();

        CapacidadesModuloPessoas capacidades = new CapacidadesModuloPessoas(
                podeChamada,
                admin,
                admin,
                naoOrientador,
                admin,
                podeChamada,
                ator.isAtivo() && ator.getPerfil() == Perfil.LIDER && ator.getSubsistema() != null
                        && ator.getSubsistema().isAtivo(),
                admin,
                admin,
                podeChamada);

        return new OpcoesPessoasResposta(capacidades, "18:00", "22:00", subsResumo, integrantes);
    }

    public List<RegistroPresencaResposta> registrarChamadaLote(Long atorId, RegistrarChamadaLoteRequisicao dados) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        if (!PoliticaPessoas.podeRegistrarChamada(ator)) {
            throw new AcessoNegadoException(
                    "Apenas Capitão, Gestor ou Líder ativo pode registrar chamada de turno.");
        }

        String turno = normalizarTurno(dados.turno());
        boolean admin = PoliticaPessoas.administraPessoas(ator);
        Map<Long, Usuario> usuariosPorId = equipe.listarUsuariosCompletos().stream()
                .collect(Collectors.toMap(Usuario::getId, Function.identity()));
        Map<Long, Subsistema> subsistemasPorId = equipe.listarSubsistemas().stream()
                .collect(Collectors.toMap(Subsistema::getId, Function.identity()));

        List<Map<String, Object>> errosLote = new ArrayList<>();
        List<ItemPreparado> preparados = new ArrayList<>();
        Map<Long, List<Intervalo>> intervalosNoLote = new LinkedHashMap<>();
        Map<Long, Integer> turnosNoLote = new LinkedHashMap<>();

        for (int i = 0; i < dados.itens().size(); i++) {
            ItemChamadaRequisicao item = dados.itens().get(i);
            Usuario alvo = usuariosPorId.get(item.usuarioId());
            if (alvo == null || alvo.getPerfil() == Perfil.ORIENTADOR) {
                errosLote.add(erroItem(i, item.usuarioId(), "FORA_DO_ESCOPO",
                        "Integrante não pertence ao escopo autorizado para chamada."));
                continue;
            }

            if (turnosNoLote.containsKey(alvo.getId())) {
                errosLote.add(erroItem(i, item.usuarioId(), "DUPLICIDADE_NO_LOTE",
                        "O mesmo integrante não pode aparecer duas vezes no mesmo turno."));
                continue;
            }
            turnosNoLote.put(alvo.getId(), i);

            VinculoResolvido vinculo = resolverVinculoHistorico(ator, admin, alvo, dados.dataRegistro(), item,
                    subsistemasPorId);
            if (vinculo.erroCodigo() != null) {
                errosLote.add(erroItem(i, item.usuarioId(), vinculo.erroCodigo(), vinculo.erroMensagem()));
                continue;
            }

            HorarioResolvido horario = resolverEValidarHorario(dados.dataRegistro(), dados.horaInicioPadrao(),
                    dados.horaFimPadrao(), dados.dataSaidaPadrao(), item);
            if (horario.erroCodigo() != null) {
                errosLote.add(erroItem(i, item.usuarioId(), horario.erroCodigo(), horario.erroMensagem()));
                continue;
            }

            String justificativa = normalizar(item.justificativa());
            if (item.situacao() == SituacaoPresenca.JUSTIFICADA && justificativa == null) {
                errosLote.add(erroItem(i, item.usuarioId(), "JUSTIFICATIVA_OBRIGATORIA",
                        "Informe o motivo para falta Justificada."));
                continue;
            }

            if (registros.findByUsuarioIdAndDataRegistroAndTurno(alvo.getId(), dados.dataRegistro(), turno).isPresent()) {
                errosLote.add(erroItem(i, item.usuarioId(), "TURNO_DUPLICADO",
                        "Já existe chamada registrada para este integrante neste turno e data."));
                continue;
            }

            if (horario.horaInicio() != null && !vinculo.vinculoEmRevisao()) {
                Intervalo novo = new Intervalo(dados.dataRegistro().atTime(horario.horaInicio()),
                        horario.dataSaida().atTime(horario.horaFim()));
                if (sobrepoeExistentes(alvo.getId(), null, novo)
                        || sobrepoeLista(intervalosNoLote.getOrDefault(alvo.getId(), List.of()), novo)) {
                    errosLote.add(erroItem(i, item.usuarioId(), "TURNO_SOBREPOSTO",
                            "O horário informado sobrepõe outro turno já registrado."));
                    continue;
                }
                intervalosNoLote.computeIfAbsent(alvo.getId(), k -> new ArrayList<>()).add(novo);
            }

            preparados.add(new ItemPreparado(alvo, vinculo.subsistema(), turno, horario, item.situacao(),
                    justificativa, normalizar(item.observacoes()), vinculo.vinculoEmRevisao(),
                    vinculo.motivoConfirmacao()));
        }

        if (!errosLote.isEmpty()) {
            throw new RegraDeNegocioException(
                    "Nenhum registro do lote foi salvo porque " + errosLote.size()
                            + " lançamento(s) precisam de ajuste.",
                    Map.of("codigo", "LOTE_CHAMADA_INVALIDO", "itensInvalidos", errosLote));
        }

        OffsetDateTime agora = OffsetDateTime.now();
        List<RegistroPresenca> salvos = new ArrayList<>(preparados.size());
        for (ItemPreparado prep : preparados) {
            RegistroPresenca salvo = registros.saveAndFlush(new RegistroPresenca(
                    prep.alvo(),
                    prep.subsistema(),
                    dados.dataRegistro(),
                    prep.turno(),
                    prep.horario().horaInicio(),
                    prep.horario().horaFim(),
                    prep.horario().dataSaida(),
                    prep.situacao(),
                    prep.justificativa(),
                    prep.observacoes(),
                    prep.vinculoEmRevisao(),
                    prep.motivoConfirmacao(),
                    ator,
                    agora));
            historicos.save(new HistoricoRegistroPresenca(
                    salvo.getId(), ator, "REGISTRADA", null, snapshotJson(salvo), prep.motivoConfirmacao(), agora));
            salvos.add(salvo);
        }
        historicos.flush();
        return salvos.stream().map(RegistroPresencaResposta::de).toList();
    }

    public RegistroPresencaResposta editarAntesDaValidacao(Long atorId, Long id, EditarPresencaRequisicao dados) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        registros.travar(id).orElseThrow(() -> new NaoEncontradoException("Registro de presença não encontrado."));
        RegistroPresenca registro = registros.buscarCompleto(id)
                .orElseThrow(() -> new NaoEncontradoException("Registro de presença não encontrado."));

        if (registro.isValidado()) {
            throw new ConflitoException(
                    "Este registro já foi validado; utilize a rota de correção administrativa.",
                    Map.of("codigo", "REGISTRO_JA_VALIDADO"));
        }
        if (!PoliticaPessoas.podeEditarPresencaAntesValidacao(ator, registro)) {
            throw new AcessoNegadoException("Seu Perfil ou Subsistema não permite editar este registro.");
        }

        HorarioResolvido horario = resolverEValidarHorario(registro.getDataRegistro(), null, null, null,
                new ItemChamadaRequisicao(registro.getUsuario().getId(), dados.situacao(), false,
                        dados.horaInicio(), dados.horaFim(), dados.dataSaida(), dados.justificativa(),
                        dados.observacoes(), null, null));
        if (horario.erroCodigo() != null) {
            throw new RegraDeNegocioException(horario.erroMensagem(), Map.of("codigo", horario.erroCodigo()));
        }

        String justificativa = normalizar(dados.justificativa());
        if (dados.situacao() == SituacaoPresenca.JUSTIFICADA && justificativa == null) {
            throw new RegraDeNegocioException(
                    "Informe o motivo para falta Justificada.",
                    Map.of("codigo", "JUSTIFICATIVA_OBRIGATORIA",
                            "erros", Map.of("justificativa", "Justificativa obrigatória.")));
        }

        if (horario.horaInicio() != null && !registro.isVinculoEmRevisao()) {
            Intervalo novo = new Intervalo(registro.getDataRegistro().atTime(horario.horaInicio()),
                    horario.dataSaida().atTime(horario.horaFim()));
            if (sobrepoeExistentes(registro.getUsuario().getId(), registro.getId(), novo)) {
                throw new RegraDeNegocioException(
                        "O novo horário sobrepõe outro turno registrado para o mesmo integrante.",
                        Map.of("codigo", "TURNO_SOBREPOSTO"));
            }
        }

        String antes = snapshotJson(registro);
        registro.atualizarDados(dados.situacao(), horario.horaInicio(), horario.horaFim(), horario.dataSaida(),
                justificativa, normalizar(dados.observacoes()));
        registros.flush();
        historicos.saveAndFlush(new HistoricoRegistroPresenca(
                registro.getId(), ator, "EDITADA_PRE_VALIDACAO", antes, snapshotJson(registro),
                normalizar(dados.motivo()), OffsetDateTime.now()));

        return RegistroPresencaResposta.de(registro);
    }

    public RegistroPresencaResposta confirmarVinculoHistorico(Long atorId, Long id,
            ConfirmarVinculoPresencaRequisicao dados) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        if (!PoliticaPessoas.administraPessoas(ator)) {
            throw new AcessoNegadoException(
                    "Apenas Capitão ou Gestor pode confirmar o Subsistema histórico de um registro.");
        }

        registros.travar(id).orElseThrow(() -> new NaoEncontradoException("Registro de presença não encontrado."));
        RegistroPresenca registro = registros.buscarCompleto(id)
                .orElseThrow(() -> new NaoEncontradoException("Registro de presença não encontrado."));
        if (!registro.isVinculoEmRevisao()) {
            throw new ConflitoException("Este registro não possui vínculo histórico pendente de revisão.");
        }

        Subsistema subsistema = equipe.listarSubsistemas().stream()
                .filter(s -> s.getId().equals(dados.subsistemaId()))
                .findFirst()
                .orElseThrow(() -> new NaoEncontradoException("Subsistema não encontrado."));

        if (registro.getHoraInicio() != null) {
            Intervalo intervalo = new Intervalo(registro.inicioTimestamp(), registro.fimTimestamp());
            if (sobrepoeExistentes(registro.getUsuario().getId(), registro.getId(), intervalo)) {
                throw new RegraDeNegocioException(
                        "Não foi possível confirmar o vínculo pois o horário sobrepõe outro turno ativo.",
                        Map.of("codigo", "TURNO_SOBREPOSTO"));
            }
        }

        String antes = snapshotJson(registro);
        String motivo = dados.motivo().strip();
        registro.confirmarVinculo(subsistema, motivo);
        registros.flush();
        historicos.saveAndFlush(new HistoricoRegistroPresenca(
                registro.getId(), ator, "VINCULO_CONFIRMADO", antes, snapshotJson(registro),
                motivo, OffsetDateTime.now()));
        return RegistroPresencaResposta.de(registro);
    }

    @Transactional(readOnly = true)
    public List<ItemHistoricoPresencaResposta> listarHistorico(Long atorId, Long id) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        RegistroPresenca registro = registros.buscarCompleto(id)
                .orElseThrow(() -> new NaoEncontradoException("Registro de presença não encontrado."));
        if (!PoliticaPessoas.podeVerPresencaIndividual(ator, registro)) {
            throw new AcessoNegadoException("Você não possui acesso ao histórico deste registro.");
        }
        return historicos.listarDoRegistro(id).stream()
                .map(ItemHistoricoPresencaResposta::de)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RegistroPresencaResposta> listar(Long atorId, Long usuarioId, Long subsistemaId,
            SituacaoPresenca situacao, Boolean validado, Boolean vinculoEmRevisao, LocalDate inicio, LocalDate fim) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        if (!ator.isAtivo() || ator.getPerfil() == Perfil.ORIENTADOR) {
            throw new AcessoNegadoException(
                    "Orientador consulta apenas indicadores agregados sem registros individuais.");
        }
        validarPeriodo(inicio, fim);

        if (ator.getPerfil() == Perfil.MEMBRO && usuarioId != null && !usuarioId.equals(ator.getId())) {
            throw new AcessoNegadoException("Você só pode consultar os seus próprios registros de presença.");
        }
        if (ator.getPerfil() == Perfil.LIDER && subsistemaId != null
                && (ator.getSubsistema() == null || !subsistemaId.equals(ator.getSubsistema().getId()))) {
            throw new AcessoNegadoException("Líder só pode consultar registros do próprio Subsistema.");
        }

        return registros.listarCompletos().stream()
                .filter(r -> PoliticaPessoas.podeVerPresencaIndividual(ator, r))
                .filter(r -> usuarioId == null || r.getUsuario().getId().equals(usuarioId))
                .filter(r -> subsistemaId == null
                        || (r.getSubsistema() != null && r.getSubsistema().getId().equals(subsistemaId)))
                .filter(r -> situacao == null || r.getSituacao() == situacao)
                .filter(r -> validado == null || r.isValidado() == validado)
                .filter(r -> vinculoEmRevisao == null || r.isVinculoEmRevisao() == vinculoEmRevisao)
                .filter(r -> inicio == null || !r.getDataRegistro().isBefore(inicio))
                .filter(r -> fim == null || !r.getDataRegistro().isAfter(fim))
                .map(RegistroPresencaResposta::de)
                .toList();
    }

    @Transactional(readOnly = true)
    public RegistroPresencaResposta buscar(Long atorId, Long id) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        if (!ator.isAtivo() || ator.getPerfil() == Perfil.ORIENTADOR) {
            throw new AcessoNegadoException(
                    "Orientador consulta apenas indicadores agregados sem registros individuais.");
        }
        RegistroPresenca registro = registros.buscarCompleto(id)
                .orElseThrow(() -> new NaoEncontradoException("Registro de presença não encontrado."));
        if (!PoliticaPessoas.podeVerPresencaIndividual(ator, registro)) {
            throw new AcessoNegadoException("Você não possui acesso a este registro de presença.");
        }
        return RegistroPresencaResposta.de(registro);
    }

    public List<RegistroPresencaResposta> validarEmLote(Long atorId, ValidarPresencasRequisicao dados) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        if (!PoliticaPessoas.administraPessoas(ator)) {
            throw new AcessoNegadoException("Apenas Capitão ou Gestor pode validar registros de presença.");
        }

        List<Long> idsUnicos = List.copyOf(new LinkedHashSet<>(dados.ids()));
        List<Map<String, Object>> errosLote = new ArrayList<>();
        List<RegistroPresenca> alvos = new ArrayList<>(idsUnicos.size());

        // Lock ordenado por ID evita deadlock; erro em qualquer item aborta todo o lote.
        List<Long> idsOrdenados = idsUnicos.stream().sorted().toList();
        for (Long id : idsOrdenados) {
            registros.travar(id);
        }

        for (int i = 0; i < idsUnicos.size(); i++) {
            Long id = idsUnicos.get(i);
            Optional<RegistroPresenca> opt = registros.buscarCompleto(id);
            if (opt.isEmpty()) {
                errosLote.add(erroItemLoteValidacao(i, id, "NAO_ENCONTRADO",
                        "Registro de presença #" + id + " não encontrado."));
                continue;
            }
            RegistroPresenca r = opt.get();
            if (r.isValidado()) {
                errosLote.add(erroItemLoteValidacao(i, id, "JA_VALIDADO",
                        "Registro #" + id + " já está validado."));
                continue;
            }
            if (r.isVinculoEmRevisao()) {
                errosLote.add(erroItemLoteValidacao(i, id, "VINCULO_EM_REVISAO",
                        "Confirme o Subsistema histórico do registro #" + id + " antes de validar."));
                continue;
            }
            alvos.add(r);
        }

        if (!errosLote.isEmpty()) {
            throw new RegraDeNegocioException(
                    "Nenhuma Validação foi aplicada porque " + errosLote.size()
                            + " registro(s) não atendem aos critérios de validação.",
                    Map.of("codigo", "LOTE_VALIDACAO_INVALIDO", "itensInvalidos", errosLote));
        }

        OffsetDateTime agora = OffsetDateTime.now();
        String obs = normalizar(dados.observacao());
        for (RegistroPresenca r : alvos) {
            String antes = snapshotJson(r);
            r.validar(ator, agora, obs);
            historicos.save(new HistoricoRegistroPresenca(
                    r.getId(), ator, "VALIDADA", antes, snapshotJson(r), obs, agora));
        }
        registros.flush();
        historicos.flush();
        return alvos.stream().map(RegistroPresencaResposta::de).toList();
    }

    public RegistroPresencaResposta corrigirPosValidacao(Long atorId, Long id,
            CorrigirPresencaValidadaRequisicao dados) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        if (!PoliticaPessoas.administraPessoas(ator)) {
            throw new AcessoNegadoException("Apenas Capitão ou Gestor pode corrigir registros já validados.");
        }

        registros.travar(id).orElseThrow(() -> new NaoEncontradoException("Registro de presença não encontrado."));
        RegistroPresenca registro = registros.buscarCompleto(id)
                .orElseThrow(() -> new NaoEncontradoException("Registro de presença não encontrado."));
        if (!registro.isValidado()) {
            throw new ConflitoException("Este registro ainda não foi validado; edite pela rota comum.");
        }

        HorarioResolvido horario = resolverEValidarHorario(registro.getDataRegistro(), null, null, null,
                new ItemChamadaRequisicao(registro.getUsuario().getId(), dados.situacao(), false,
                        dados.horaInicio(), dados.horaFim(), dados.dataSaida(), dados.justificativa(),
                        dados.observacoes(), null, null));
        if (horario.erroCodigo() != null) {
            throw new RegraDeNegocioException(horario.erroMensagem(), Map.of("codigo", horario.erroCodigo()));
        }

        String justificativa = normalizar(dados.justificativa());
        if (dados.situacao() == SituacaoPresenca.JUSTIFICADA && justificativa == null) {
            throw new RegraDeNegocioException(
                    "Informe o motivo para falta Justificada.",
                    Map.of("codigo", "JUSTIFICATIVA_OBRIGATORIA",
                            "erros", Map.of("justificativa", "Justificativa obrigatória.")));
        }

        if (horario.horaInicio() != null && !registro.isVinculoEmRevisao()) {
            Intervalo novo = new Intervalo(registro.getDataRegistro().atTime(horario.horaInicio()),
                    horario.dataSaida().atTime(horario.horaFim()));
            if (sobrepoeExistentes(registro.getUsuario().getId(), registro.getId(), novo)) {
                throw new RegraDeNegocioException(
                        "O novo horário sobrepõe outro turno registrado para o mesmo integrante.",
                        Map.of("codigo", "TURNO_SOBREPOSTO"));
            }
        }

        String antes = snapshotJson(registro);
        String motivo = dados.motivo().strip();
        registro.atualizarDados(dados.situacao(), horario.horaInicio(), horario.horaFim(), horario.dataSaida(),
                justificativa, normalizar(dados.observacoes()));
        registro.limparValidacao();
        registros.flush();
        historicos.saveAndFlush(new HistoricoRegistroPresenca(
                registro.getId(), ator, "CORRIGIDA_POS_VALIDACAO", antes, snapshotJson(registro),
                motivo, OffsetDateTime.now()));
        return RegistroPresencaResposta.de(registro);
    }

    @Transactional(readOnly = true)
    public IndicadoresPresencaResposta indicadores(Long atorId, LocalDate inicio, LocalDate fim, Long subsistemaId,
            Long usuarioId) {
        return indicadores(atorId, null, inicio, fim, subsistemaId, usuarioId);
    }

    @Transactional(readOnly = true)
    public IndicadoresPresencaResposta indicadores(Long atorId, String mes, LocalDate inicio, LocalDate fim,
            Long subsistemaId, Long usuarioId) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        if (!ator.isAtivo()) {
            throw new AcessoNegadoException("Conta inativa.");
        }
        PeriodoIndicadores periodo = resolverPeriodo(mes, inicio, fim);
        LocalDate inicioEfetivo = periodo.inicio();
        LocalDate fimEfetivo = periodo.fim();

        boolean orientador = ator.getPerfil() == Perfil.ORIENTADOR;
        if (orientador && usuarioId != null) {
            throw new AcessoNegadoException(
                    "Orientador consulta apenas indicadores agregados da equipe e de Subsistemas ativos.");
        }
        if (orientador && subsistemaId != null) {
            equipe.listarSubsistemas().stream()
                    .filter(s -> s.getId().equals(subsistemaId))
                    .findFirst()
                    .ifPresent(s -> {
                        if (!s.isAtivo()) {
                            throw new AcessoNegadoException(
                                    "Orientador consulta apenas indicadores agregados da equipe e de Subsistemas ativos.");
                        }
                    });
        }
        if (ator.getPerfil() == Perfil.MEMBRO) {
            if (subsistemaId != null || (usuarioId != null && !usuarioId.equals(ator.getId()))) {
                throw new AcessoNegadoException("Você só pode consultar os próprios indicadores.");
            }
        }
        if (ator.getPerfil() == Perfil.LIDER && subsistemaId != null
                && (ator.getSubsistema() == null || !subsistemaId.equals(ator.getSubsistema().getId()))) {
            throw new AcessoNegadoException("Líder só pode consultar indicadores do próprio Subsistema.");
        }

        List<PontoIndicador> base = new ArrayList<>();
        for (RegistroPresenca r : registros.listarCompletos()) {
            if (r.isValidado()) {
                base.add(new PontoIndicador(
                        r.getUsuario(),
                        r.getSubsistema(),
                        r.getDataRegistro(),
                        r.getSituacao(),
                        r.duracaoMinutos(),
                        r.getSituacao() == SituacaoPresenca.PRESENTE && r.getHoraInicio() == null));
            }
        }

        List<ParticipacaoEvento> participacoesValidadas = participacoes.listarValidadas().stream()
                .filter(p -> p.getSituacao() != SituacaoParticipacao.PREVISTA)
                .toList();
        if (!participacoesValidadas.isEmpty()) {
            Map<Long, EventoIndicadorInfo> infoEventos = contextoEventos.buscarEventosPorIds(
                    participacoesValidadas.stream().map(ParticipacaoEvento::getEventoId).toList());
            for (ParticipacaoEvento p : participacoesValidadas) {
                EventoIndicadorInfo info = infoEventos.get(p.getEventoId());
                if (info == null || info.isCancelado()) {
                    continue;
                }
                LocalDate dataEvento = info.inicioEm().atZoneSameInstant(CalendarioConfig.FUSO_DA_EQUIPE).toLocalDate();
                SituacaoPresenca sit = SituacaoPresenca.valueOf(p.getSituacao().name());
                base.add(new PontoIndicador(
                        p.getUsuario(),
                        p.getUsuario().getSubsistema(),
                        dataEvento,
                        sit,
                        0L,
                        sit == SituacaoPresenca.PRESENTE));
            }
        }

        List<PontoIndicador> validados = base.stream()
                .filter(r -> inicioEfetivo == null || !r.data().isBefore(inicioEfetivo))
                .filter(r -> fimEfetivo == null || !r.data().isAfter(fimEfetivo))
                .filter(r -> subsistemaId == null
                        || (r.subsistema() != null && r.subsistema().getId().equals(subsistemaId)))
                .filter(r -> usuarioId == null || r.usuario().getId().equals(usuarioId))
                .filter(r -> {
                    if (ator.getPerfil().administraEquipe() || orientador) {
                        return true;
                    }
                    if (ator.getPerfil() == Perfil.LIDER) {
                        return r.usuario().getId().equals(ator.getId())
                                || (ator.getSubsistema() != null && r.subsistema() != null
                                        && r.subsistema().getId().equals(ator.getSubsistema().getId()));
                    }
                    return r.usuario().getId().equals(ator.getId());
                })
                .toList();

        IndicadorAgregado resumoEquipe = calcularAgregado(validados);

        List<IndicadorSubsistema> porSubsistema;
        if (ator.getPerfil() == Perfil.MEMBRO) {
            porSubsistema = List.of();
        } else {
            Map<Long, List<PontoIndicador>> agrupadoSub = validados.stream()
                    .filter(r -> r.subsistema() != null)
                    .collect(Collectors.groupingBy(r -> r.subsistema().getId()));
            List<Subsistema> subsistemasVisiveis = equipe.listarSubsistemas().stream()
                    .filter(s -> ator.getPerfil().administraEquipe() || (orientador ? s.isAtivo()
                            : (ator.getSubsistema() != null && ator.getSubsistema().getId().equals(s.getId()))))
                    .filter(s -> subsistemaId == null || s.getId().equals(subsistemaId))
                    .sorted(POR_NOME_SUBSISTEMA)
                    .toList();
            porSubsistema = subsistemasVisiveis.stream()
                    .map(s -> new IndicadorSubsistema(
                            Resumo.de(s),
                            s.isAtivo(),
                            calcularAgregado(agrupadoSub.getOrDefault(s.getId(), List.of()))))
                    .toList();
        }

        List<IndicadorIntegrante> porIntegrante;
        if (orientador) {
            porIntegrante = List.of();
        } else {
            Map<Long, List<PontoIndicador>> agrupadoUser = validados.stream()
                    .collect(Collectors.groupingBy(r -> r.usuario().getId()));
            porIntegrante = agrupadoUser.values().stream()
                    .map(lista -> {
                        Usuario u = lista.get(0).usuario();
                        return new IndicadorIntegrante(
                                Resumo.de(u),
                                u.getSubsistema() == null ? null : Resumo.de(u.getSubsistema()),
                                calcularAgregado(lista));
                    })
                    .sorted(Comparator.comparing(i -> i.usuario().nome(), String.CASE_INSENSITIVE_ORDER))
                    .toList();
        }

        return new IndicadoresPresencaResposta(inicioEfetivo, fimEfetivo, resumoEquipe, porSubsistema, porIntegrante);
    }

    private static IndicadorAgregado calcularAgregado(List<PontoIndicador> lista) {
        long presentes = lista.stream().filter(r -> r.situacao() == SituacaoPresenca.PRESENTE).count();
        long ausentes = lista.stream().filter(r -> r.situacao() == SituacaoPresenca.AUSENTE).count();
        long justificadas = lista.stream().filter(r -> r.situacao() == SituacaoPresenca.JUSTIFICADA).count();
        long elegiveis = presentes + ausentes;
        boolean possuiDados = elegiveis > 0;
        BigDecimal freq = possuiDados
                ? BigDecimal.valueOf(presentes * 100.0).divide(BigDecimal.valueOf(elegiveis), 2, RoundingMode.HALF_UP)
                : null;
        String msg = possuiDados ? null : "Sem dados para calcular";
        long minutos = lista.stream().mapToLong(PontoIndicador::duracaoMinutos).sum();
        long presentesSemHorario = lista.stream()
                .filter(PontoIndicador::semHorario)
                .count();
        return new IndicadorAgregado(
                lista.size(),
                presentes,
                ausentes,
                justificadas,
                elegiveis,
                possuiDados,
                freq,
                msg,
                minutos,
                presentesSemHorario);
    }

    private record PontoIndicador(Usuario usuario, Subsistema subsistema, LocalDate data,
            SituacaoPresenca situacao, long duracaoMinutos, boolean semHorario) {
    }

    private static Map<String, Object> erroItemLoteValidacao(int indice, Long registroId, String codigo,
            String mensagem) {
        Map<String, Object> erro = new LinkedHashMap<>();
        erro.put("indice", indice);
        erro.put("registroId", registroId);
        erro.put("codigo", codigo);
        erro.put("mensagem", mensagem);
        return erro;
    }

    private PeriodoIndicadores resolverPeriodo(String mes, LocalDate inicio, LocalDate fim) {
        boolean temMes = mes != null && !mes.isBlank();
        if (temMes && (inicio != null || fim != null)) {
            throw new RegraDeNegocioException(
                    "Informe o parâmetro mes ou o intervalo inicio/fim, não ambos.",
                    Map.of("codigo", "PERIODO_INVALIDO", "erros", Map.of("mes", "Conflita com inicio/fim.")));
        }
        if (temMes) {
            try {
                YearMonth ym = YearMonth.parse(mes.strip());
                return new PeriodoIndicadores(ym.atDay(1), ym.atEndOfMonth());
            } catch (DateTimeParseException ex) {
                throw new RegraDeNegocioException(
                        "Mês inválido. Use o formato AAAA-MM.",
                        Map.of("codigo", "MES_INVALIDO", "erros", Map.of("mes", "Formato esperado: AAAA-MM.")));
            }
        }
        if (inicio == null && fim == null) {
            YearMonth atual = YearMonth.from(CalendarioConfig.hoje(relogio));
            return new PeriodoIndicadores(atual.atDay(1), atual.atEndOfMonth());
        }
        validarPeriodo(inicio, fim);
        return new PeriodoIndicadores(inicio, fim);
    }

    private record PeriodoIndicadores(LocalDate inicio, LocalDate fim) {
    }

    private static void validarPeriodo(LocalDate inicio, LocalDate fim) {
        if (inicio != null && fim != null && inicio.isAfter(fim)) {
            throw new RegraDeNegocioException(
                    "A data inicial não pode ser posterior à data final.",
                    Map.of("codigo", "PERIODO_INVALIDO", "erros", Map.of("inicio", "Início maior que fim.")));
        }
    }

    private VinculoResolvido resolverVinculoHistorico(Usuario ator, boolean admin, Usuario alvo,
            LocalDate dataRegistro, ItemChamadaRequisicao item, Map<Long, Subsistema> subsistemasPorId) {
        if (alvo.getPerfil() == Perfil.CAPITAO_ADMIN) {
            if (!admin) {
                return VinculoResolvido.erro("FORA_DO_ESCOPO",
                        "Integrante não pertence ao Subsistema autorizado na data informada.");
            }
            if (item.subsistemaConfirmadoId() != null) {
                return VinculoResolvido.erro("CAPITAO_SEM_SUBSISTEMA",
                        "O Capitão é registrado sem Subsistema.");
            }
            return new VinculoResolvido(null, false, null, null, null);
        }

        List<RegistroDeAuditoria> eventos = auditorias.listarHistoricoDoUsuario(alvo.getId());
        Long subResolvidoId = null;
        boolean encontradoViaTransferencia = false;
        for (RegistroDeAuditoria ev : eventos) {
            if (!"TRANSFERIDO".equals(ev.getAcao()) && !"PERFIL_ALTERADO".equals(ev.getAcao())) {
                continue;
            }
            LocalDate diaEvento = ev.getRegistradoEm().atZoneSameInstant(CalendarioConfig.FUSO_DA_EQUIPE).toLocalDate();
            if (diaEvento.isAfter(dataRegistro)
                    && !Objects.equals(ev.getSubsistemaOrigemId(), ev.getSubsistemaDestinoId())) {
                subResolvidoId = ev.getSubsistemaOrigemId();
                encontradoViaTransferencia = true;
                break;
            }
        }

        LocalDate diaCriacao = alvo.getCriadoEm().atZoneSameInstant(CalendarioConfig.FUSO_DA_EQUIPE).toLocalDate();
        boolean lacuna = false;
        if (!encontradoViaTransferencia) {
            if (dataRegistro.isBefore(diaCriacao) || alvo.getSubsistema() == null) {
                lacuna = true;
            } else {
                subResolvidoId = alvo.getSubsistema().getId();
            }
        } else if (subResolvidoId == null) {
            lacuna = true;
        }

        if (lacuna) {
            if (!admin) {
                return VinculoResolvido.erro("FORA_DO_ESCOPO",
                        "Integrante não pertence ao Subsistema autorizado na data informada.");
            }
            if (item.subsistemaConfirmadoId() != null) {
                Subsistema confirmado = subsistemasPorId.get(item.subsistemaConfirmadoId());
                if (confirmado == null) {
                    return VinculoResolvido.erro("SUBSISTEMA_INEXISTENTE", "Subsistema confirmado não encontrado.");
                }
                String motivo = normalizar(item.motivoConfirmacaoVinculo());
                if (motivo == null) {
                    return VinculoResolvido.erro("MOTIVO_CONFIRMACAO_OBRIGATORIO",
                            "Informe justificativa ao confirmar o Subsistema histórico.");
                }
                return new VinculoResolvido(confirmado, false, motivo, null, null);
            }
            return new VinculoResolvido(null, true, null, null, null);
        }

        Subsistema subsistema = subsistemasPorId.get(subResolvidoId);
        if (subsistema == null) {
            return VinculoResolvido.erro("SUBSISTEMA_INEXISTENTE", "Subsistema histórico não encontrado.");
        }
        if (!admin && !PoliticaPessoas.pertenceAoSubsistema(ator, subsistema)) {
            return VinculoResolvido.erro("FORA_DO_ESCOPO",
                    "Integrante não pertence ao Subsistema autorizado na data informada.");
        }
        return new VinculoResolvido(subsistema, false, null, null, null);
    }

    protected HorarioResolvido resolverEValidarHorario(LocalDate dataRegistro, LocalTime padraoInicio,
            LocalTime padraoFim, LocalDate padraoDataSaida, ItemChamadaRequisicao item) {
        if (item.situacao() != SituacaoPresenca.PRESENTE) {
            if (item.horaInicio() != null || item.horaFim() != null || item.dataSaida() != null) {
                return HorarioResolvido.erro("HORARIO_NAO_PERMITIDO",
                        "Apenas registros de PRESENTE aceitam horários de entrada e saída.");
            }
            return new HorarioResolvido(null, null, null, null, null);
        }

        LocalTime inicio = item.horaInicio();
        LocalTime fim = item.horaFim();
        LocalDate dataSaida = item.dataSaida();
        if (inicio == null && fim == null && Boolean.TRUE.equals(item.usarHorarioPadrao())) {
            inicio = padraoInicio;
            fim = padraoFim;
            dataSaida = padraoDataSaida;
        }

        if (inicio == null && fim == null && dataSaida == null) {
            return new HorarioResolvido(null, null, null, null, null);
        }
        if (inicio == null || fim == null) {
            return HorarioResolvido.erro("HORARIO_INCOMPLETO",
                    "Informe horaInicio e horaFim juntos ou deixe ambos vazios.");
        }
        LocalDate saida = dataSaida != null ? dataSaida : dataRegistro;
        if (!saida.atTime(fim).isAfter(dataRegistro.atTime(inicio))) {
            String msg = dataSaida == null && !fim.isAfter(inicio)
                    ? "Turno que cruza a meia-noite exige informar dataSaida posterior à data inicial."
                    : "A data/hora de saída deve ser estritamente posterior à entrada.";
            return HorarioResolvido.erro("HORARIO_INVALIDO", msg);
        }
        return new HorarioResolvido(inicio, fim, saida, null, null);
    }

    protected boolean sobrepoeExistentes(Long usuarioId, Long ignorarRegistroId, Intervalo novo) {
        for (RegistroPresenca r : registros.listarDoUsuario(usuarioId)) {
            if (ignorarRegistroId != null && r.getId().equals(ignorarRegistroId)) {
                continue;
            }
            if (r.isVinculoEmRevisao() || r.getHoraInicio() == null || r.getHoraFim() == null
                    || r.getDataSaida() == null) {
                continue;
            }
            Intervalo existente = new Intervalo(r.inicioTimestamp(), r.fimTimestamp());
            if (existente.sobrepoe(novo)) {
                return true;
            }
        }
        return false;
    }

    private static boolean sobrepoeLista(List<Intervalo> lista, Intervalo novo) {
        for (Intervalo it : lista) {
            if (it.sobrepoe(novo)) {
                return true;
            }
        }
        return false;
    }

    protected String snapshotJson(RegistroPresenca r) {
        Map<String, Object> mapa = new LinkedHashMap<>();
        mapa.put("subsistemaId", r.getSubsistema() == null ? null : r.getSubsistema().getId());
        mapa.put("situacao", r.getSituacao().name());
        mapa.put("horaInicio", r.getHoraInicio() == null ? null : r.getHoraInicio().toString());
        mapa.put("horaFim", r.getHoraFim() == null ? null : r.getHoraFim().toString());
        mapa.put("dataSaida", r.getDataSaida() == null ? null : r.getDataSaida().toString());
        mapa.put("justificativa", r.getJustificativa());
        mapa.put("observacoes", r.getObservacoes());
        mapa.put("vinculoEmRevisao", r.isVinculoEmRevisao());
        mapa.put("validadoEm", r.getValidadoEm() == null ? null : r.getValidadoEm().toString());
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

    private static String normalizarTurno(String turno) {
        if (turno == null || turno.isBlank()) {
            return TURNO_PADRAO;
        }
        return turno.strip().toUpperCase(Locale.ROOT);
    }

    protected static String normalizar(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }

    protected record Intervalo(LocalDateTime inicio, LocalDateTime fim) {
        boolean sobrepoe(Intervalo outro) {
            return inicio.isBefore(outro.fim) && outro.inicio.isBefore(fim);
        }
    }

    protected record HorarioResolvido(LocalTime horaInicio, LocalTime horaFim, LocalDate dataSaida, String erroCodigo,
            String erroMensagem) {
        static HorarioResolvido erro(String codigo, String msg) {
            return new HorarioResolvido(null, null, null, codigo, msg);
        }
    }

    private record VinculoResolvido(Subsistema subsistema, boolean vinculoEmRevisao, String motivoConfirmacao,
            String erroCodigo, String erroMensagem) {
        static VinculoResolvido erro(String codigo, String msg) {
            return new VinculoResolvido(null, false, null, codigo, msg);
        }
    }

    private record ItemPreparado(Usuario alvo, Subsistema subsistema, String turno, HorarioResolvido horario,
            SituacaoPresenca situacao, String justificativa, String observacoes, boolean vinculoEmRevisao,
            String motivoConfirmacao) {
    }
}
