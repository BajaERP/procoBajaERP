package com.procobajaerp.backend.documentacao.service;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.procobajaerp.backend.documentacao.domain.CategoriaDocumento;
import com.procobajaerp.backend.documentacao.domain.ConfidencialidadeDocumento;
import com.procobajaerp.backend.documentacao.domain.Documento;
import com.procobajaerp.backend.documentacao.domain.HistoricoOperacaoDocumento;
import com.procobajaerp.backend.documentacao.domain.PoliticaDocumentos;
import com.procobajaerp.backend.documentacao.domain.SolicitacaoExclusaoDocumento;
import com.procobajaerp.backend.documentacao.domain.VersaoDocumento;
import com.procobajaerp.backend.documentacao.dto.BibliotecaDocumentosResposta;
import com.procobajaerp.backend.documentacao.dto.CapacidadesDocumentoResposta;
import com.procobajaerp.backend.documentacao.dto.CapacidadesModuloDocumentosResposta;
import com.procobajaerp.backend.documentacao.dto.CategoriaDocumentoResposta;
import com.procobajaerp.backend.documentacao.dto.DocumentoDetalheResposta;
import com.procobajaerp.backend.documentacao.dto.DocumentoResumoResposta;
import com.procobajaerp.backend.documentacao.dto.HistoricoOperacaoDocumentoResposta;
import com.procobajaerp.backend.documentacao.dto.OpcoesDocumentosResposta;
import com.procobajaerp.backend.documentacao.repository.CategoriaDocumentoRepository;
import com.procobajaerp.backend.documentacao.repository.DocumentoRepository;
import com.procobajaerp.backend.documentacao.repository.HistoricoOperacaoDocumentoRepository;
import com.procobajaerp.backend.documentacao.repository.SolicitacaoExclusaoDocumentoRepository;
import com.procobajaerp.backend.documentacao.repository.VersaoDocumentoRepository;
import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.equipe.domain.Subsistema;
import com.procobajaerp.backend.equipe.domain.Usuario;
import com.procobajaerp.backend.equipe.repository.SubsistemaRepository;
import com.procobajaerp.backend.equipe.repository.UsuarioRepository;
import com.procobajaerp.backend.shared.NaoEncontradoException;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Fachada de leitura autorizada e montagem de respostas da biblioteca de Documentação.
 * Reutilizável tanto pelos demais serviços do Módulo 05 quanto por módulos consumidores.
 */
@Service
public class DocumentoConsultaService {

    private static final TypeReference<Map<String, Object>> MAPA_JSON = new TypeReference<>() {
    };

    private final DocumentoRepository documentos;
    private final CategoriaDocumentoRepository categorias;
    private final VersaoDocumentoRepository versoes;
    private final SolicitacaoExclusaoDocumentoRepository solicitacoes;
    private final HistoricoOperacaoDocumentoRepository historico;
    private final SubsistemaRepository subsistemas;
    private final UsuarioRepository usuarios;
    private final JsonMapper jsonMapper;
    private final RelogioDocumentos relogio;

    public DocumentoConsultaService(
            DocumentoRepository documentos,
            CategoriaDocumentoRepository categorias,
            VersaoDocumentoRepository versoes,
            SolicitacaoExclusaoDocumentoRepository solicitacoes,
            HistoricoOperacaoDocumentoRepository historico,
            SubsistemaRepository subsistemas,
            UsuarioRepository usuarios,
            JsonMapper jsonMapper,
            RelogioDocumentos relogio) {
        this.documentos = documentos;
        this.categorias = categorias;
        this.versoes = versoes;
        this.solicitacoes = solicitacoes;
        this.historico = historico;
        this.subsistemas = subsistemas;
        this.usuarios = usuarios;
        this.jsonMapper = jsonMapper;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public OpcoesDocumentosResposta opcoes(Long usuarioId) {
        Usuario ator = buscarAtor(usuarioId);
        List<CategoriaDocumentoResposta> listaCategorias = categorias.findAllByOrderByNomeAsc().stream()
                .map(DocumentoConsultaService::resumoCategoria)
                .toList();
        List<OpcoesDocumentosResposta.SubsistemaDocumentoResumo> subsistemasAtivos = subsistemas
                .findByAtivoTrueOrderByNomeAsc().stream()
                .map(DocumentoConsultaService::resumoSubsistema)
                .toList();
        return new OpcoesDocumentosResposta(
                capacidadesModulo(ator),
                listaCategorias,
                subsistemasAtivos,
                PoliticaDocumentos.classificacoesVisiveisParaEnvio(ator));
    }

    @Transactional(readOnly = true)
    public BibliotecaDocumentosResposta consultarBiblioteca(
            Long usuarioId,
            Long categoriaId,
            ConfidencialidadeDocumento confidencialidade,
            Boolean restritoASubsistemas,
            Long subsistemaAssociadoId,
            Long subsistemaAutorizadoId,
            String busca,
            boolean incluirLixeira) {
        Usuario ator = buscarAtor(usuarioId);
        boolean mostrarLixeira = incluirLixeira && PoliticaDocumentos.ehGestaoSuperior(ator);
        String termo = busca == null || busca.isBlank() ? null : busca.trim().toLowerCase();

        List<DocumentoResumoResposta> itens = documentos.listarCompletos().stream()
                .filter(d -> PoliticaDocumentos.podeConsultar(ator, d))
                .filter(d -> mostrarLixeira || d.isAtivo())
                .filter(d -> categoriaId == null || d.getCategoria().getId().equals(categoriaId))
                .filter(d -> confidencialidade == null || d.getConfidencialidade() == confidencialidade)
                .filter(d -> restritoASubsistemas == null || d.isRestritoASubsistemas() == restritoASubsistemas)
                .filter(d -> subsistemaAssociadoId == null || d.associaSubsistema(subsistemaAssociadoId))
                .filter(d -> subsistemaAutorizadoId == null || d.autorizaSubsistema(subsistemaAutorizadoId))
                .filter(d -> termo == null || contemTermo(d, termo))
                .map(d -> montarResumo(d, ator))
                .toList();

        return new BibliotecaDocumentosResposta(capacidadesModulo(ator), itens);
    }

    @Transactional(readOnly = true)
    public DocumentoDetalheResposta buscarDetalhe(Long usuarioId, Long documentoId) {
        Usuario ator = buscarAtor(usuarioId);
        Documento documento = buscarDocumentoAutorizado(ator, documentoId);
        return montarDetalhe(documento, ator);
    }

    @Transactional(readOnly = true)
    public List<DocumentoResumoResposta> listarPorSubsistema(Long usuarioId, Long subsistemaId) {
        Usuario ator = buscarAtor(usuarioId);
        if (!subsistemas.existsById(subsistemaId)) {
            throw new NaoEncontradoException("Subsistema não encontrado.");
        }
        return documentos.listarCompletos().stream()
                .filter(Documento::isAtivo)
                .filter(d -> d.associaSubsistema(subsistemaId))
                .filter(d -> PoliticaDocumentos.podeConsultar(ator, d))
                .map(d -> montarResumo(d, ator))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<HistoricoOperacaoDocumentoResposta> listarHistorico(Long usuarioId, Long documentoId) {
        Usuario ator = buscarAtor(usuarioId);
        Documento documento = buscarDocumentoAutorizado(ator, documentoId);
        return historico.listarPorDocumento(documento.getId()).stream()
                .map(h -> new HistoricoOperacaoDocumentoResposta(
                        h.getId(),
                        documento.getId(),
                        h.getOperacao(),
                        resumoUsuario(h.getOperadoPor()),
                        h.getOperadoEm(),
                        lerJson(h.getDadosAnteriores()),
                        lerJson(h.getDadosNovos())))
                .toList();
    }

    public Usuario buscarAtor(Long usuarioId) {
        return usuarios.buscarCompleto(usuarioId)
                .orElseThrow(() -> new NaoEncontradoException("Usuário autenticado não encontrado."));
    }

    public Documento buscarDocumentoAutorizado(Usuario ator, Long documentoId) {
        Documento documento = documentos.buscarCompleto(documentoId)
                .orElseThrow(() -> new NaoEncontradoException("Documento não encontrado."));
        if (!PoliticaDocumentos.podeConsultar(ator, documento)) {
            throw new NaoEncontradoException("Documento não encontrado.");
        }
        return documento;
    }

    public DocumentoDetalheResposta montarDetalhe(Documento documento, Usuario ator) {
        List<VersaoDocumento> listaVersoes = versoes.listarPorDocumento(documento.getId());
        SolicitacaoExclusaoDocumento ultima = solicitacoes.listarPorDocumento(documento.getId()).stream()
                .findFirst()
                .orElse(null);

        return new DocumentoDetalheResposta(
                documento.getId(),
                documento.getDriveFileId(),
                documento.getNome(),
                documento.getMimeType(),
                documento.getTamanhoBytes(),
                resumoCategoria(documento.getCategoria()),
                documento.getConfidencialidade(),
                documento.isRestritoASubsistemas(),
                documento.isAtivo(),
                documento.getEnviadoALixeiraEm(),
                resumoUsuario(documento.getEnviadoPor()),
                documento.getCriadoNoDriveEm(),
                documento.getCadastradoNoErpEm(),
                documento.getUltimaSincronizacaoEm(),
                ordenarSubsistemas(documento.getSubsistemasAssociados()),
                ordenarSubsistemas(documento.getSubsistemasAutorizados()),
                listaVersoes.stream()
                        .map(v -> new DocumentoDetalheResposta.VersaoResumo(
                                v.getId(),
                                v.getDriveRevisionId(),
                                v.getRotuloVersao(),
                                v.getModificadoNoDriveEm(),
                                resumoUsuario(v.getModificadoPor()),
                                v.getRegistradaNoErpEm(),
                                resumoUsuario(v.getRegistradaPor()),
                                v.getObservacoes()))
                        .toList(),
                ultima == null ? null : resumoSolicitacao(ultima),
                capacidadesDocumento(ator, documento));
    }

    public DocumentoResumoResposta montarResumo(Documento documento, Usuario ator) {
        return new DocumentoResumoResposta(
                documento.getId(),
                documento.getDriveFileId(),
                documento.getNome(),
                documento.getMimeType(),
                documento.getTamanhoBytes(),
                resumoCategoria(documento.getCategoria()),
                documento.getConfidencialidade(),
                documento.isRestritoASubsistemas(),
                documento.isAtivo(),
                documento.getEnviadoALixeiraEm(),
                resumoUsuario(documento.getEnviadoPor()),
                documento.getCadastradoNoErpEm(),
                documento.getUltimaSincronizacaoEm(),
                ordenarSubsistemas(documento.getSubsistemasAssociados()),
                ordenarSubsistemas(documento.getSubsistemasAutorizados()),
                capacidadesDocumento(ator, documento));
    }

    public void registrarHistorico(
            Documento documento,
            Usuario ator,
            String operacao,
            Map<String, Object> dadosAnteriores,
            Map<String, Object> dadosNovos) {
        historico.save(new HistoricoOperacaoDocumento(
                documento,
                ator,
                operacao,
                escreverJson(dadosAnteriores),
                escreverJson(dadosNovos),
                relogio.agora()));
    }

    public static CapacidadesModuloDocumentosResposta capacidadesModulo(Usuario ator) {
        boolean ehGestao = PoliticaDocumentos.ehGestaoSuperior(ator);
        return new CapacidadesModuloDocumentosResposta(
                ehGestao,
                ehGestao,
                ator.isAtivo() && (ehGestao || (ator.getPerfil() != Perfil.ORIENTADOR && ator.getSubsistema() != null)),
                ehGestao,
                PoliticaDocumentos.podeGerenciarFinanceiroConfidencial(ator),
                ehGestao,
                PoliticaDocumentos.classificacoesVisiveisParaEnvio(ator));
    }

    public static CapacidadesDocumentoResposta capacidadesDocumento(Usuario ator, Documento documento) {
        boolean podeGerenciar = PoliticaDocumentos.podeGerenciarMetadados(ator, documento);
        return new CapacidadesDocumentoResposta(
                podeGerenciar,
                podeGerenciar && PoliticaDocumentos.podeReclassificar(ator, documento, documento.getConfidencialidade()),
                PoliticaDocumentos.podePublicarVersao(ator, documento),
                PoliticaDocumentos.podeSolicitarExclusao(ator, documento),
                PoliticaDocumentos.podeDecidirExclusao(ator, documento),
                PoliticaDocumentos.podeRestaurar(ator, documento));
    }

    public static CategoriaDocumentoResposta resumoCategoria(CategoriaDocumento categoria) {
        return new CategoriaDocumentoResposta(categoria.getId(), categoria.getNome(), categoria.getDescricao());
    }

    public static OpcoesDocumentosResposta.SubsistemaDocumentoResumo resumoSubsistema(Subsistema s) {
        return new OpcoesDocumentosResposta.SubsistemaDocumentoResumo(s.getId(), s.getNome(), s.isAtivo());
    }

    public static DocumentoResumoResposta.UsuarioResumo resumoUsuario(Usuario usuario) {
        return usuario == null ? null : new DocumentoResumoResposta.UsuarioResumo(usuario.getId(), usuario.getNome());
    }

    public static DocumentoDetalheResposta.SolicitacaoExclusaoResumo resumoSolicitacao(SolicitacaoExclusaoDocumento s) {
        return new DocumentoDetalheResposta.SolicitacaoExclusaoResumo(
                s.getId(),
                s.getStatus(),
                s.getMotivo(),
                resumoUsuario(s.getSolicitante()),
                s.getSolicitadaEm(),
                resumoUsuario(s.getAnalisadaPor()),
                s.getAnalisadaEm(),
                s.getJustificativaDecisao(),
                s.getConfirmadaNoDriveEm());
    }

    private static List<OpcoesDocumentosResposta.SubsistemaDocumentoResumo> ordenarSubsistemas(
            Collection<Subsistema> lista) {
        return lista.stream()
                .sorted(Comparator.comparing(Subsistema::getNome, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Subsistema::getId))
                .map(DocumentoConsultaService::resumoSubsistema)
                .toList();
    }

    private static boolean contemTermo(Documento d, String termo) {
        return d.getNome().toLowerCase().contains(termo)
                || d.getCategoria().getNome().toLowerCase().contains(termo);
    }

    private String escreverJson(Map<String, Object> mapa) {
        if (mapa == null) {
            return null;
        }
        return jsonMapper.writeValueAsString(mapa);
    }

    private Map<String, Object> lerJson(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        return jsonMapper.readValue(json, MAPA_JSON);
    }
}
