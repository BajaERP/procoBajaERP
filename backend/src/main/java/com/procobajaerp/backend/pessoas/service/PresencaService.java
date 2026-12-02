package com.procobajaerp.backend.pessoas.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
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
import com.procobajaerp.backend.pessoas.domain.PoliticaPessoas;
import com.procobajaerp.backend.pessoas.domain.RegistroPresenca;
import com.procobajaerp.backend.pessoas.domain.SituacaoPresenca;
import com.procobajaerp.backend.pessoas.dto.ConfirmarVinculoPresencaRequisicao;
import com.procobajaerp.backend.pessoas.dto.EditarPresencaRequisicao;
import com.procobajaerp.backend.pessoas.dto.ItemHistoricoPresencaResposta;
import com.procobajaerp.backend.pessoas.dto.OpcoesPessoasResposta;
import com.procobajaerp.backend.pessoas.dto.OpcoesPessoasResposta.CapacidadesModuloPessoas;
import com.procobajaerp.backend.pessoas.dto.OpcoesPessoasResposta.IntegranteOpcao;
import com.procobajaerp.backend.pessoas.dto.OpcoesPessoasResposta.SubsistemaPessoasResumo;
import com.procobajaerp.backend.pessoas.dto.RegistrarChamadaLoteRequisicao;
import com.procobajaerp.backend.pessoas.dto.RegistrarChamadaLoteRequisicao.ItemChamadaRequisicao;
import com.procobajaerp.backend.pessoas.dto.RegistroPresencaResposta;
import com.procobajaerp.backend.pessoas.repository.HistoricoRegistroPresencaRepository;
import com.procobajaerp.backend.pessoas.repository.RegistroPresencaRepository;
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
    private final RegistroDeAuditoriaRepository auditorias;
    private final CatalogoEquipeService equipe;
    private final JsonMapper json;

    public PresencaService(RegistroPresencaRepository registros,
            HistoricoRegistroPresencaRepository historicos,
            RegistroDeAuditoriaRepository auditorias,
            CatalogoEquipeService equipe,
            JsonMapper json) {
        this.registros = registros;
        this.historicos = historicos;
        this.auditorias = auditorias;
        this.equipe = equipe;
        this.json = json;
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
