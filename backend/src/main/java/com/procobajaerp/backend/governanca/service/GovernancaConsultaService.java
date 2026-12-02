package com.procobajaerp.backend.governanca.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.procobajaerp.backend.equipe.domain.Usuario;
import com.procobajaerp.backend.equipe.dto.Resumo;
import com.procobajaerp.backend.equipe.service.CatalogoEquipeService;
import com.procobajaerp.backend.governanca.domain.DocumentoGovernanca;
import com.procobajaerp.backend.governanca.domain.HistoricoEdicaoGovernanca;
import com.procobajaerp.backend.governanca.domain.PoliticaGovernanca;
import com.procobajaerp.backend.governanca.domain.SituacaoVigencia;
import com.procobajaerp.backend.governanca.domain.StatusVersaoGovernanca;
import com.procobajaerp.backend.governanca.domain.VersaoGovernanca;
import com.procobajaerp.backend.governanca.dto.DocumentoGovernancaDetalhe;
import com.procobajaerp.backend.governanca.dto.DocumentoGovernancaResumo;
import com.procobajaerp.backend.governanca.dto.ItemHistoricoEdicaoResposta;
import com.procobajaerp.backend.governanca.dto.OpcoesGovernancaResposta;
import com.procobajaerp.backend.governanca.dto.OpcoesGovernancaResposta.CapacidadesGovernanca;
import com.procobajaerp.backend.governanca.dto.VersaoGovernancaDetalhe;
import com.procobajaerp.backend.governanca.repository.DocumentoGovernancaRepository;
import com.procobajaerp.backend.governanca.repository.HistoricoEdicaoGovernancaRepository;
import com.procobajaerp.backend.governanca.repository.VersaoGovernancaRepository;
import com.procobajaerp.backend.shared.AcessoNegadoException;
import com.procobajaerp.backend.shared.NaoEncontradoException;

@Service
@Transactional(readOnly = true)
public class GovernancaConsultaService {

    private final DocumentoGovernancaRepository documentos;
    private final VersaoGovernancaRepository versoes;
    private final HistoricoEdicaoGovernancaRepository historicos;
    private final CatalogoEquipeService equipe;
    private final RelogioGovernanca relogio;

    public GovernancaConsultaService(DocumentoGovernancaRepository documentos,
            VersaoGovernancaRepository versoes,
            HistoricoEdicaoGovernancaRepository historicos,
            CatalogoEquipeService equipe,
            RelogioGovernanca relogio) {
        this.documentos = documentos;
        this.versoes = versoes;
        this.historicos = historicos;
        this.equipe = equipe;
        this.relogio = relogio;
    }

    public OpcoesGovernancaResposta opcoes(Long atorId) {
        Usuario ator = buscarAtorAtivo(atorId);
        boolean admin = PoliticaGovernanca.administraGovernanca(ator);
        boolean capitao = PoliticaGovernanca.ehCapitao(ator);

        Map<Long, List<VersaoGovernanca>> versoesPorDoc = versoes.listarTodasCompletas().stream()
                .collect(Collectors.groupingBy(v -> v.getDocumento().getId()));
        List<String> tipos = documentos.listarTodos().stream()
                .filter(d -> {
                    if (admin) {
                        return true;
                    }
                    return versoesPorDoc.getOrDefault(d.getId(), List.of()).stream()
                            .anyMatch(v -> v.getStatus() == StatusVersaoGovernanca.PUBLICADA);
                })
                .map(DocumentoGovernanca::getTipo)
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();

        return new OpcoesGovernancaResposta(
                new CapacidadesGovernanca(admin, admin, capitao, capitao, admin),
                tipos);
    }

    public List<DocumentoGovernancaResumo> listarDocumentos(Long atorId, String busca, String tipo,
            SituacaoVigencia situacao, Boolean incluirRascunhos) {
        Usuario ator = buscarAtorAtivo(atorId);
        boolean admin = PoliticaGovernanca.administraGovernanca(ator);
        boolean mostrarRascunhos = admin && !Boolean.FALSE.equals(incluirRascunhos);
        OffsetDateTime agora = relogio.agora();

        if (!admin && situacao == SituacaoVigencia.RASCUNHO) {
            return List.of();
        }

        String buscaNorm = normalizarLower(busca);
        String tipoNorm = normalizarLower(tipo);

        Map<Long, List<VersaoGovernanca>> porDoc = versoes.listarTodasCompletas().stream()
                .collect(Collectors.groupingBy(v -> v.getDocumento().getId()));

        return documentos.listarTodos().stream()
                .filter(d -> buscaNorm == null
                        || d.getTitulo().toLowerCase(Locale.ROOT).contains(buscaNorm)
                        || d.getTipo().toLowerCase(Locale.ROOT).contains(buscaNorm))
                .filter(d -> tipoNorm == null || d.getTipo().toLowerCase(Locale.ROOT).equals(tipoNorm))
                .map(d -> {
                    List<VersaoGovernanca> visiveis = porDoc.getOrDefault(d.getId(), List.of()).stream()
                            .filter(v -> mostrarRascunhos || v.getStatus() == StatusVersaoGovernanca.PUBLICADA)
                            .toList();
                    if (visiveis.isEmpty()) {
                        return null;
                    }
                    if (situacao != null && visiveis.stream().noneMatch(v -> v.situacaoEm(agora) == situacao)) {
                        return null;
                    }
                    return resumir(d, visiveis, admin, agora);
                })
                .filter(r -> r != null)
                .toList();
    }

    public DocumentoGovernancaDetalhe buscarDocumento(Long atorId, Long documentoId) {
        Usuario ator = buscarAtorAtivo(atorId);
        boolean admin = PoliticaGovernanca.administraGovernanca(ator);
        OffsetDateTime agora = relogio.agora();

        DocumentoGovernanca doc = documentos.buscarCompleto(documentoId)
                .orElseThrow(() -> new NaoEncontradoException("Documento de governança não encontrado."));
        List<VersaoGovernanca> visiveis = versoes.listarDoDocumento(documentoId).stream()
                .filter(v -> admin || v.getStatus() == StatusVersaoGovernanca.PUBLICADA)
                .toList();
        if (!admin && visiveis.isEmpty()) {
            throw new NaoEncontradoException("Documento de governança não encontrado.");
        }

        Map<Long, List<HistoricoEdicaoGovernanca>> histPorVersao = admin
                ? carregarHistoricos(visiveis.stream().map(VersaoGovernanca::getId).toList())
                : Map.of();

        List<VersaoGovernancaDetalhe> detalhes = visiveis.stream()
                .map(v -> detalhar(v, admin, agora, histPorVersao.getOrDefault(v.getId(), List.of())))
                .toList();
        VersaoGovernancaDetalhe vigente = detalhes.stream()
                .filter(v -> v.situacaoVigencia() == SituacaoVigencia.VIGENTE)
                .findFirst()
                .orElse(null);
        VersaoGovernancaDetalhe futura = detalhes.stream()
                .filter(v -> v.situacaoVigencia() == SituacaoVigencia.FUTURA)
                .findFirst()
                .orElse(null);

        return new DocumentoGovernancaDetalhe(
                doc.getId(),
                doc.getTitulo(),
                doc.getTipo(),
                doc.getDescricao(),
                doc.isAtivo(),
                Resumo.de(doc.getCriadoPor()),
                doc.getCriadoEm(),
                detalhes.size(),
                vigente,
                futura,
                detalhes);
    }

    public VersaoGovernancaDetalhe buscarVigente(Long atorId, Long documentoId, OffsetDateTime instante) {
        Usuario ator = buscarAtorAtivo(atorId);
        boolean admin = PoliticaGovernanca.administraGovernanca(ator);
        documentos.buscarCompleto(documentoId)
                .orElseThrow(() -> new NaoEncontradoException("Documento de governança não encontrado."));

        OffsetDateTime referencia = instante != null ? instante : relogio.agora();
        VersaoGovernanca encontrada = versoes.listarDoDocumento(documentoId).stream()
                .filter(v -> v.ehVigenteEm(referencia))
                .findFirst()
                .orElseThrow(() -> new NaoEncontradoException(
                        "Nenhuma Versão vigente encontrada para este Documento na data informada."));

        List<HistoricoEdicaoGovernanca> hist = admin ? historicos.listarDaVersao(encontrada.getId()) : List.of();
        return detalhar(encontrada, admin, relogio.agora(), hist);
    }

    public VersaoGovernancaDetalhe buscarVersao(Long atorId, Long versaoId) {
        Usuario ator = buscarAtorAtivo(atorId);
        boolean admin = PoliticaGovernanca.administraGovernanca(ator);
        VersaoGovernanca v = versoes.buscarCompleta(versaoId)
                .orElseThrow(() -> new NaoEncontradoException("Versão de governança não encontrada."));
        if (!admin && v.getStatus() == StatusVersaoGovernanca.RASCUNHO) {
            throw new NaoEncontradoException("Versão de governança não encontrada.");
        }
        List<HistoricoEdicaoGovernanca> hist = admin ? historicos.listarDaVersao(versaoId) : List.of();
        return detalhar(v, admin, relogio.agora(), hist);
    }

    public static String calcularRevisaoHash(VersaoGovernanca v, List<HistoricoEdicaoGovernanca> historico) {
        long ultimoHistId = historico.isEmpty() ? 0L : historico.get(historico.size() - 1).getId();
        String base = v.getId() + "|" + v.getNumeroVersao() + "|"
                + (v.getProntaEm() == null ? "" : v.getProntaEm().toInstant().toString())
                + "|" + ultimoHistId + "|" + v.getConteudo();
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(base.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível", e);
        }
    }

    VersaoGovernancaDetalhe detalhar(VersaoGovernanca v, boolean admin, OffsetDateTime agora,
            List<HistoricoEdicaoGovernanca> hist) {
        return new VersaoGovernancaDetalhe(
                v.getId(),
                v.getDocumento().getId(),
                v.getDocumento().getTitulo(),
                v.getDocumento().getTipo(),
                v.getNumeroVersao(),
                v.getConteudo(),
                v.getStatus(),
                v.situacaoEm(agora),
                Resumo.de(v.getCriadaPor()),
                v.getCriadaEm(),
                admin ? v.getProntaEm() : null,
                admin && v.getProntaPor() != null ? Resumo.de(v.getProntaPor()) : null,
                v.getAprovadaPor() == null ? null : Resumo.de(v.getAprovadaPor()),
                v.getAprovadaEm(),
                v.getPublicadaEm(),
                v.getVigenciaInicio(),
                v.getVigenciaFim(),
                v.getFimPor() == null ? null : Resumo.de(v.getFimPor()),
                v.getMotivoFim(),
                admin ? calcularRevisaoHash(v, hist) : null,
                admin ? hist.stream().map(ItemHistoricoEdicaoResposta::de).toList() : List.of());
    }

    private DocumentoGovernancaResumo resumir(DocumentoGovernanca doc, List<VersaoGovernanca> visiveis,
            boolean admin, OffsetDateTime agora) {
        VersaoGovernanca vigente = visiveis.stream()
                .filter(v -> v.situacaoEm(agora) == SituacaoVigencia.VIGENTE)
                .findFirst().orElse(null);
        VersaoGovernanca futura = visiveis.stream()
                .filter(v -> v.situacaoEm(agora) == SituacaoVigencia.FUTURA)
                .findFirst().orElse(null);
        boolean temRascunho = admin && visiveis.stream()
                .anyMatch(v -> v.getStatus() == StatusVersaoGovernanca.RASCUNHO);
        SituacaoVigencia principal = vigente != null
                ? SituacaoVigencia.VIGENTE
                : (futura != null ? SituacaoVigencia.FUTURA : visiveis.get(0).situacaoEm(agora));
        return new DocumentoGovernancaResumo(
                doc.getId(),
                doc.getTitulo(),
                doc.getTipo(),
                doc.getDescricao(),
                doc.isAtivo(),
                visiveis.size(),
                vigente == null ? null : vigente.getId(),
                vigente == null ? null : vigente.getNumeroVersao(),
                vigente == null ? null : vigente.getVigenciaInicio(),
                futura == null ? null : futura.getId(),
                futura == null ? null : futura.getNumeroVersao(),
                futura == null ? null : futura.getVigenciaInicio(),
                temRascunho,
                principal);
    }

    private Map<Long, List<HistoricoEdicaoGovernanca>> carregarHistoricos(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return historicos.listarDasVersoes(ids).stream()
                .collect(Collectors.groupingBy(HistoricoEdicaoGovernanca::getVersaoId));
    }

    private Usuario buscarAtorAtivo(Long atorId) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        if (!ator.isAtivo()) {
            throw new AcessoNegadoException("Conta inativa.");
        }
        return ator;
    }

    private static String normalizarLower(String s) {
        if (s == null) {
            return null;
        }
        String limpo = s.strip();
        return limpo.isEmpty() ? null : limpo.toLowerCase(Locale.ROOT);
    }
}
