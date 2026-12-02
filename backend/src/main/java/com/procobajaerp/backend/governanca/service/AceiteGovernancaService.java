package com.procobajaerp.backend.governanca.service;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.procobajaerp.backend.equipe.domain.Usuario;
import com.procobajaerp.backend.equipe.dto.Resumo;
import com.procobajaerp.backend.equipe.service.CatalogoEquipeService;
import com.procobajaerp.backend.governanca.domain.AceiteGovernanca;
import com.procobajaerp.backend.governanca.domain.PoliticaGovernanca;
import com.procobajaerp.backend.governanca.domain.SituacaoAceitePessoal;
import com.procobajaerp.backend.governanca.domain.SituacaoVigencia;
import com.procobajaerp.backend.governanca.domain.StatusVersaoGovernanca;
import com.procobajaerp.backend.governanca.domain.VersaoGovernanca;
import com.procobajaerp.backend.governanca.dto.AcompanhamentoVersaoResposta;
import com.procobajaerp.backend.governanca.dto.AcompanhamentoVersaoResposta.ItemAcompanhamentoIntegrante;
import com.procobajaerp.backend.governanca.dto.AcompanhamentoVersaoResposta.TotaisAcompanhamento;
import com.procobajaerp.backend.governanca.dto.ComprovanteAceiteResposta;
import com.procobajaerp.backend.governanca.dto.ItemPendenciaGovernancaResposta;
import com.procobajaerp.backend.governanca.dto.MinhasPendenciasGovernancaResposta;
import com.procobajaerp.backend.governanca.repository.AceiteGovernancaRepository;
import com.procobajaerp.backend.governanca.repository.VersaoGovernancaRepository;
import com.procobajaerp.backend.shared.AcessoNegadoException;
import com.procobajaerp.backend.shared.ConflitoException;
import com.procobajaerp.backend.shared.NaoEncontradoException;

@Service
@Transactional
public class AceiteGovernancaService {

    private final VersaoGovernancaRepository versoes;
    private final AceiteGovernancaRepository aceites;
    private final CatalogoEquipeService equipe;
    private final RelogioGovernanca relogio;
    private final JdbcTemplate jdbc;

    public AceiteGovernancaService(VersaoGovernancaRepository versoes,
            AceiteGovernancaRepository aceites,
            CatalogoEquipeService equipe,
            RelogioGovernanca relogio,
            JdbcTemplate jdbc) {
        this.versoes = versoes;
        this.aceites = aceites;
        this.equipe = equipe;
        this.relogio = relogio;
        this.jdbc = jdbc;
    }

    public ComprovanteAceiteResposta registrarCiencia(Long atorId, Long versaoId) {
        Usuario ator = buscarAtorAtivo(atorId);
        VersaoGovernanca v = buscarVersaoParaConfirmacao(ator, versaoId);
        OffsetDateTime agora = relogio.agora();
        SituacaoVigencia sit = v.situacaoEm(agora);

        if (sit != SituacaoVigencia.VIGENTE && sit != SituacaoVigencia.FUTURA) {
            throw new ConflitoException(
                    "Esta Versão não aceita novas confirmações no estado atual.",
                    Map.of("codigo", "VERSAO_NAO_ACEITAVEL", "statusAtual", sit.name()));
        }

        AceiteGovernanca existente = aceites.buscarPorVersaoEUsuario(versaoId, atorId).orElse(null);
        Long pubLogId = sit == SituacaoVigencia.FUTURA ? buscarIdLogPublicacao(versaoId) : null;
        if (sit == SituacaoVigencia.FUTURA && !ehElegivelParaConfirmacao(ator, v, existente, agora, pubLogId)) {
            throw new ConflitoException(
                    "Versão futura só recebe confirmação antecipada de Usuários ativos na publicação.",
                    Map.of("codigo", "VERSAO_NAO_ACEITAVEL", "statusAtual", sit.name()));
        }

        jdbc.update("""
                INSERT INTO aceites_governanca (versao_governanca_id, usuario_id, atribuida_em)
                VALUES (?, ?, ?)
                ON CONFLICT (versao_governanca_id, usuario_id) DO NOTHING
                """, versaoId, atorId, agora);

        AceiteGovernanca registro = aceites.travarPorVersaoEUsuario(versaoId, atorId)
                .orElseThrow(() -> new IllegalStateException("Falha ao localizar aceite após inserção."));
        registro.registrarCiencia(agora);
        aceites.flush();
        return paraComprovante(ator, v, registro, agora);
    }

    public ComprovanteAceiteResposta registrarAceite(Long atorId, Long versaoId) {
        Usuario ator = buscarAtorAtivo(atorId);
        VersaoGovernanca v = buscarVersaoParaConfirmacao(ator, versaoId);
        OffsetDateTime agora = relogio.agora();
        SituacaoVigencia sit = v.situacaoEm(agora);

        if (sit != SituacaoVigencia.VIGENTE && sit != SituacaoVigencia.FUTURA) {
            throw new ConflitoException(
                    "Esta Versão não aceita novas confirmações no estado atual.",
                    Map.of("codigo", "VERSAO_NAO_ACEITAVEL", "statusAtual", sit.name()));
        }

        AceiteGovernanca existente = aceites.buscarPorVersaoEUsuario(versaoId, atorId).orElse(null);
        Long pubLogId = sit == SituacaoVigencia.FUTURA ? buscarIdLogPublicacao(versaoId) : null;
        if (sit == SituacaoVigencia.FUTURA && !ehElegivelParaConfirmacao(ator, v, existente, agora, pubLogId)) {
            throw new ConflitoException(
                    "Versão futura só recebe Aceite antecipado de Usuários ativos na publicação.",
                    Map.of("codigo", "VERSAO_NAO_ACEITAVEL", "statusAtual", sit.name()));
        }

        jdbc.update("""
                INSERT INTO aceites_governanca (versao_governanca_id, usuario_id, atribuida_em)
                VALUES (?, ?, ?)
                ON CONFLICT (versao_governanca_id, usuario_id) DO NOTHING
                """, versaoId, atorId, agora);

        AceiteGovernanca registro = aceites.travarPorVersaoEUsuario(versaoId, atorId)
                .orElseThrow(() -> new IllegalStateException("Falha ao localizar aceite após inserção."));
        registro.registrarAceite(agora);
        aceites.flush();
        return paraComprovante(ator, v, registro, agora);
    }

    @Transactional(readOnly = true)
    public ComprovanteAceiteResposta consultarComprovante(Long atorId, Long versaoId) {
        Usuario ator = buscarAtorAtivo(atorId);
        boolean admin = PoliticaGovernanca.administraGovernanca(ator);
        VersaoGovernanca v = versoes.buscarCompleta(versaoId)
                .orElseThrow(() -> new NaoEncontradoException("Versão de governança não encontrada."));
        if (v.getStatus() == StatusVersaoGovernanca.RASCUNHO) {
            throw new NaoEncontradoException(admin
                    ? "Rascunho ainda não possui comprovante de confirmação."
                    : "Versão de governança não encontrada.");
        }

        OffsetDateTime agora = relogio.agora();
        AceiteGovernanca registro = aceites.buscarPorVersaoEUsuario(versaoId, atorId).orElse(null);
        Long pubLogId = v.situacaoEm(agora) == SituacaoVigencia.FUTURA ? buscarIdLogPublicacao(versaoId) : null;
        boolean elegivel = ehElegivelParaConfirmacao(ator, v, registro, agora, pubLogId);
        boolean possuiConfirmacao = registro != null
                && (registro.getCienciaEm() != null || registro.getAceiteEm() != null);

        if (!possuiConfirmacao && !elegivel) {
            throw new NaoEncontradoException("Nenhum comprovante ou pendência encontrada para esta Versão.");
        }
        return paraComprovante(ator, v, registro, agora);
    }

    @Transactional(readOnly = true)
    public MinhasPendenciasGovernancaResposta minhasPendencias(Long atorId) {
        Usuario ator = buscarAtorAtivo(atorId);
        OffsetDateTime agora = relogio.agora();

        Map<Long, AceiteGovernanca> aceitesPorVersao = new HashMap<>();
        for (AceiteGovernanca a : aceites.listarDoUsuario(atorId)) {
            aceitesPorVersao.put(a.getVersao().getId(), a);
        }

        List<ItemPendenciaGovernancaResposta> itens = new ArrayList<>();
        int cientesSemAceite = 0;

        List<VersaoGovernanca> candidatas = versoes.listarTodasCompletas().stream()
                .filter(v -> v.getStatus() == StatusVersaoGovernanca.PUBLICADA)
                .filter(v -> {
                    SituacaoVigencia sit = v.situacaoEm(agora);
                    return sit == SituacaoVigencia.VIGENTE || sit == SituacaoVigencia.FUTURA;
                })
                .sorted(Comparator.comparing(VersaoGovernanca::getVigenciaInicio)
                        .thenComparingInt(VersaoGovernanca::getNumeroVersao))
                .toList();

        for (VersaoGovernanca v : candidatas) {
            AceiteGovernanca reg = aceitesPorVersao.get(v.getId());
            if (reg != null && reg.getAceiteEm() != null) {
                continue;
            }
            Long pubLogId = v.situacaoEm(agora) == SituacaoVigencia.FUTURA ? buscarIdLogPublicacao(v.getId()) : null;
            if (!ehElegivelParaConfirmacao(ator, v, reg, agora, pubLogId)) {
                continue;
            }
            boolean ciente = reg != null && reg.getCienciaEm() != null;
            if (ciente) {
                cientesSemAceite++;
            }
            SituacaoAceitePessoal sitAceite = ciente
                    ? SituacaoAceitePessoal.CIENTE_PENDENTE_ACEITE
                    : SituacaoAceitePessoal.PENDENTE;
            itens.add(new ItemPendenciaGovernancaResposta(
                    v.getDocumento().getId(),
                    v.getDocumento().getTitulo(),
                    v.getDocumento().getTipo(),
                    v.getId(),
                    v.getNumeroVersao(),
                    v.situacaoEm(agora),
                    v.getVigenciaInicio(),
                    reg == null ? null : reg.getCienciaEm(),
                    null,
                    reg == null ? null : reg.getAtribuidaEm(),
                    sitAceite,
                    "/governanca/documentos/" + v.getDocumento().getId() + "?versao=" + v.getId()));
        }

        return new MinhasPendenciasGovernancaResposta(itens.size(), cientesSemAceite, itens);
    }

    @Transactional(readOnly = true)
    public List<ComprovanteAceiteResposta> meusAceites(Long atorId) {
        Usuario ator = buscarAtorAtivo(atorId);
        OffsetDateTime agora = relogio.agora();

        Map<Long, ComprovanteAceiteResposta> mapa = new LinkedHashMap<>();
        for (AceiteGovernanca reg : aceites.listarDoUsuario(atorId)) {
            VersaoGovernanca v = reg.getVersao();
            SituacaoVigencia sit = v.situacaoEm(agora);
            boolean temConfirmacao = reg.getCienciaEm() != null || reg.getAceiteEm() != null;
            if (sit == SituacaoVigencia.VIGENTE || temConfirmacao) {
                mapa.put(v.getId(), paraComprovante(ator, v, reg, agora));
            } else if (sit == SituacaoVigencia.FUTURA) {
                Long pubLogId = buscarIdLogPublicacao(v.getId());
                if (ehElegivelParaConfirmacao(ator, v, reg, agora, pubLogId)) {
                    mapa.put(v.getId(), paraComprovante(ator, v, reg, agora));
                }
            }
        }

        for (VersaoGovernanca v : versoes.listarTodasCompletas()) {
            if (v.getStatus() == StatusVersaoGovernanca.PUBLICADA
                    && v.situacaoEm(agora) == SituacaoVigencia.VIGENTE
                    && !mapa.containsKey(v.getId())) {
                mapa.put(v.getId(), paraComprovante(ator, v, null, agora));
            }
        }

        return mapa.values().stream()
                .sorted(Comparator.comparing(ComprovanteAceiteResposta::tituloDocumento, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Comparator.comparingInt(ComprovanteAceiteResposta::numeroVersao).reversed()))
                .toList();
    }

    @Transactional(readOnly = true)
    public AcompanhamentoVersaoResposta acompanharVersao(Long atorId, Long versaoId) {
        Usuario ator = buscarAtorAtivo(atorId);
        if (!PoliticaGovernanca.administraGovernanca(ator)) {
            throw new AcessoNegadoException(
                    "Apenas Capitão e Gestores podem acompanhar Ciência e Aceite da equipe.");
        }

        VersaoGovernanca v = versoes.buscarCompleta(versaoId)
                .orElseThrow(() -> new NaoEncontradoException("Versão de governança não encontrada."));
        if (v.getStatus() == StatusVersaoGovernanca.RASCUNHO) {
            throw new ConflitoException(
                    "Rascunho ainda não publicado não possui acompanhamento de equipe.",
                    Map.of("codigo", "RASCUNHO_SEM_ACOMPANHAMENTO", "statusAtual", StatusVersaoGovernanca.RASCUNHO.name()));
        }

        OffsetDateTime agora = relogio.agora();
        SituacaoVigencia sit = v.situacaoEm(agora);
        boolean versaoAberta = sit == SituacaoVigencia.VIGENTE || sit == SituacaoVigencia.FUTURA;
        Long pubLogId = sit == SituacaoVigencia.FUTURA ? buscarIdLogPublicacao(versaoId) : null;

        Map<Long, AceiteGovernanca> aceitesPorUsuario = new HashMap<>();
        for (AceiteGovernanca a : aceites.listarDaVersao(versaoId)) {
            aceitesPorUsuario.put(a.getUsuario().getId(), a);
        }

        List<Usuario> usuariosOrdenados = equipe.listarUsuariosCompletos().stream()
                .sorted(Comparator.comparing(Usuario::getNome, String.CASE_INSENSITIVE_ORDER)
                        .thenComparingLong(Usuario::getId))
                .toList();

        List<ItemAcompanhamentoIntegrante> ativos = new ArrayList<>();
        List<ItemAcompanhamentoIntegrante> inativos = new ArrayList<>();

        int elegiveisAtivos = 0;
        int cienciaRegistrada = 0;
        int aceitesConcluidos = 0;
        int cientesSemAceite = 0;
        int pendentes = 0;

        for (Usuario u : usuariosOrdenados) {
            AceiteGovernanca reg = aceitesPorUsuario.get(u.getId());
            boolean temConfirmacao = reg != null && (reg.getCienciaEm() != null || reg.getAceiteEm() != null);

            if (!u.isAtivo()) {
                if (temConfirmacao) {
                    SituacaoAceitePessoal sitInativo = reg.getAceiteEm() != null
                            ? SituacaoAceitePessoal.ACEITO
                            : SituacaoAceitePessoal.DISPENSADA_HISTORICA;
                    inativos.add(new ItemAcompanhamentoIntegrante(
                            Resumo.de(u),
                            u.getPerfil().name(),
                            false,
                            sitInativo,
                            reg.getAtribuidaEm(),
                            reg.getCienciaEm(),
                            reg.getAceiteEm()));
                }
                continue;
            }

            boolean elegivel = versaoAberta && ehElegivelParaConfirmacao(u, v, reg, agora, pubLogId);
            if (elegivel) {
                elegiveisAtivos++;
                SituacaoAceitePessoal sitAtivo = derivarSituacaoAceite(v, reg, true, agora);
                if (reg != null && reg.getCienciaEm() != null) {
                    cienciaRegistrada++;
                }
                if (reg != null && reg.getAceiteEm() != null) {
                    aceitesConcluidos++;
                } else {
                    pendentes++;
                    if (reg != null && reg.getCienciaEm() != null) {
                        cientesSemAceite++;
                    }
                }
                ativos.add(new ItemAcompanhamentoIntegrante(
                        Resumo.de(u),
                        u.getPerfil().name(),
                        true,
                        sitAtivo,
                        reg == null ? null : reg.getAtribuidaEm(),
                        reg == null ? null : reg.getCienciaEm(),
                        reg == null ? null : reg.getAceiteEm()));
            } else if (temConfirmacao) {
                if (reg.getCienciaEm() != null) {
                    cienciaRegistrada++;
                }
                if (reg.getAceiteEm() != null) {
                    aceitesConcluidos++;
                }
                SituacaoAceitePessoal sitHist = reg.getAceiteEm() != null
                        ? SituacaoAceitePessoal.ACEITO
                        : SituacaoAceitePessoal.DISPENSADA_HISTORICA;
                ativos.add(new ItemAcompanhamentoIntegrante(
                        Resumo.de(u),
                        u.getPerfil().name(),
                        true,
                        sitHist,
                        reg.getAtribuidaEm(),
                        reg.getCienciaEm(),
                        reg.getAceiteEm()));
            }
        }

        return new AcompanhamentoVersaoResposta(
                v.getId(),
                v.getNumeroVersao(),
                v.getDocumento().getId(),
                v.getDocumento().getTitulo(),
                sit,
                v.getVigenciaInicio(),
                v.getVigenciaFim(),
                v.getMotivoFim(),
                new TotaisAcompanhamento(
                        elegiveisAtivos,
                        cienciaRegistrada,
                        aceitesConcluidos,
                        cientesSemAceite,
                        pendentes),
                ativos,
                inativos);
    }

    boolean ehElegivelParaConfirmacao(Usuario u, VersaoGovernanca v, AceiteGovernanca registro,
            OffsetDateTime agora, Long pubLogId) {
        if (!u.isAtivo()) {
            return false;
        }
        SituacaoVigencia sit = v.situacaoEm(agora);
        if (sit == SituacaoVigencia.VIGENTE) {
            return true;
        }
        if (sit == SituacaoVigencia.FUTURA) {
            return registro != null
                    && (registro.getAceiteEm() != null || !foiDesativadoOuReativadoApos(u.getId(), pubLogId));
        }
        return false;
    }

    Long buscarIdLogPublicacao(Long versaoId) {
        return jdbc.query("""
                SELECT max(id) FROM logs_auditoria
                WHERE upper(entidade) = 'VERSAO_GOVERNANCA' AND registro_id = ? AND acao = 'PUBLICADA'
                """, rs -> rs.next() ? rs.getObject(1, Long.class) : null, versaoId);
    }

    boolean foiDesativadoOuReativadoApos(Long usuarioId, Long pubLogId) {
        if (pubLogId == null) {
            return false;
        }
        Boolean existe = jdbc.queryForObject("""
                SELECT exists(
                    SELECT 1 FROM logs_auditoria
                    WHERE upper(entidade) = 'USUARIO'
                      AND registro_id = ?
                      AND acao IN ('DESATIVADO', 'REATIVADO')
                      AND id > ?
                )""", Boolean.class, usuarioId, pubLogId);
        return Boolean.TRUE.equals(existe);
    }

    static SituacaoAceitePessoal derivarSituacaoAceite(VersaoGovernanca v, AceiteGovernanca reg,
            boolean elegivel, OffsetDateTime agora) {
        if (reg != null && reg.getAceiteEm() != null) {
            return SituacaoAceitePessoal.ACEITO;
        }
        SituacaoVigencia sit = v.situacaoEm(agora);
        if (!elegivel || sit == SituacaoVigencia.ENCERRADA || sit == SituacaoVigencia.CANCELADA) {
            return SituacaoAceitePessoal.DISPENSADA_HISTORICA;
        }
        if (reg != null && reg.getCienciaEm() != null) {
            return SituacaoAceitePessoal.CIENTE_PENDENTE_ACEITE;
        }
        return SituacaoAceitePessoal.PENDENTE;
    }

    private ComprovanteAceiteResposta paraComprovante(Usuario u, VersaoGovernanca v, AceiteGovernanca reg,
            OffsetDateTime agora) {
        SituacaoVigencia sit = v.situacaoEm(agora);
        Long pubLogId = sit == SituacaoVigencia.FUTURA ? buscarIdLogPublicacao(v.getId()) : null;
        boolean elegivel = ehElegivelParaConfirmacao(u, v, reg, agora, pubLogId);
        return new ComprovanteAceiteResposta(
                Resumo.de(u),
                v.getDocumento().getId(),
                v.getDocumento().getTitulo(),
                v.getDocumento().getTipo(),
                v.getId(),
                v.getNumeroVersao(),
                sit,
                derivarSituacaoAceite(v, reg, elegivel, agora),
                v.getVigenciaInicio(),
                reg == null ? null : reg.getAtribuidaEm(),
                reg == null ? null : reg.getCienciaEm(),
                reg == null ? null : reg.getAceiteEm());
    }

    private VersaoGovernanca buscarVersaoParaConfirmacao(Usuario ator, Long versaoId) {
        boolean admin = PoliticaGovernanca.administraGovernanca(ator);
        VersaoGovernanca v = versoes.buscarCompleta(versaoId)
                .orElseThrow(() -> new NaoEncontradoException("Versão de governança não encontrada."));
        if (v.getStatus() == StatusVersaoGovernanca.RASCUNHO) {
            if (!admin) {
                throw new NaoEncontradoException("Versão de governança não encontrada.");
            }
            throw new ConflitoException(
                    "Rascunhos ainda não aceitam Ciência nem Aceite.",
                    Map.of("codigo", "VERSAO_NAO_ACEITAVEL", "statusAtual", StatusVersaoGovernanca.RASCUNHO.name()));
        }
        return v;
    }

    private Usuario buscarAtorAtivo(Long atorId) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        if (!ator.isAtivo()) {
            throw new AcessoNegadoException("Conta inativa.");
        }
        return ator;
    }
}
