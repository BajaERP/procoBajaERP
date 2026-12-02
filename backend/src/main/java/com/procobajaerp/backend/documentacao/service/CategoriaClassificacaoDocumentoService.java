package com.procobajaerp.backend.documentacao.service;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.procobajaerp.backend.documentacao.domain.CategoriaDocumento;
import com.procobajaerp.backend.documentacao.domain.ConfidencialidadeDocumento;
import com.procobajaerp.backend.documentacao.domain.Documento;
import com.procobajaerp.backend.documentacao.domain.PoliticaDocumentos;
import com.procobajaerp.backend.documentacao.dto.AlterarCategoriaDocumentoRequisicao;
import com.procobajaerp.backend.documentacao.dto.AtualizarSubsistemasDocumentoRequisicao;
import com.procobajaerp.backend.documentacao.dto.CategoriaDocumentoResposta;
import com.procobajaerp.backend.documentacao.dto.DocumentoDetalheResposta;
import com.procobajaerp.backend.documentacao.dto.ReclassificarDocumentoRequisicao;
import com.procobajaerp.backend.documentacao.dto.SalvarCategoriaDocumentoRequisicao;
import com.procobajaerp.backend.documentacao.repository.CategoriaDocumentoRepository;
import com.procobajaerp.backend.equipe.domain.Subsistema;
import com.procobajaerp.backend.equipe.domain.Usuario;
import com.procobajaerp.backend.equipe.repository.SubsistemaRepository;
import com.procobajaerp.backend.shared.AcessoNegadoException;
import com.procobajaerp.backend.shared.ConflitoException;
import com.procobajaerp.backend.shared.NaoEncontradoException;
import com.procobajaerp.backend.shared.RegraDeNegocioException;

@Service
public class CategoriaClassificacaoDocumentoService {

    private final DocumentoConsultaService consulta;
    private final CategoriaDocumentoRepository categorias;
    private final SubsistemaRepository subsistemas;

    public CategoriaClassificacaoDocumentoService(
            DocumentoConsultaService consulta,
            CategoriaDocumentoRepository categorias,
            SubsistemaRepository subsistemas) {
        this.consulta = consulta;
        this.categorias = categorias;
        this.subsistemas = subsistemas;
    }

    @Transactional(readOnly = true)
    public List<CategoriaDocumentoResposta> listarCategorias(Long usuarioId) {
        Usuario ator = consulta.buscarAtor(usuarioId);
        if (!ator.isAtivo()) {
            throw new AcessoNegadoException("Usuário inativo.");
        }
        return categorias.findAllByOrderByNomeAsc().stream()
                .map(DocumentoConsultaService::resumoCategoria)
                .toList();
    }

    @Transactional
    public CategoriaDocumentoResposta criarCategoria(Long usuarioId, SalvarCategoriaDocumentoRequisicao req) {
        Usuario ator = consulta.buscarAtor(usuarioId);
        if (!PoliticaDocumentos.ehGestaoSuperior(ator)) {
            throw new AcessoNegadoException("Apenas Capitão ou Gestor pode criar categorias de documentos.");
        }
        String nome = req.nome().trim();
        if (categorias.findByNomeIgnoreCase(nome).isPresent()) {
            throw new ConflitoException("Já existe uma categoria de documento com este nome.");
        }
        CategoriaDocumento criada = categorias.saveAndFlush(new CategoriaDocumento(nome, normalizar(req.descricao())));
        return DocumentoConsultaService.resumoCategoria(criada);
    }

    @Transactional
    public CategoriaDocumentoResposta editarCategoria(
            Long usuarioId,
            Long categoriaId,
            SalvarCategoriaDocumentoRequisicao req) {
        Usuario ator = consulta.buscarAtor(usuarioId);
        if (!PoliticaDocumentos.ehGestaoSuperior(ator)) {
            throw new AcessoNegadoException("Apenas Capitão ou Gestor pode editar categorias de documentos.");
        }
        CategoriaDocumento categoria = categorias.findById(categoriaId)
                .orElseThrow(() -> new NaoEncontradoException("Categoria de documento não encontrada."));
        String nome = req.nome().trim();
        categorias.findByNomeIgnoreCase(nome)
                .filter(outra -> !outra.getId().equals(categoriaId))
                .ifPresent(outra -> {
                    throw new ConflitoException("Já existe uma categoria de documento com este nome.");
                });
        categoria.editar(nome, normalizar(req.descricao()));
        return DocumentoConsultaService.resumoCategoria(categoria);
    }

    @Transactional
    public DocumentoDetalheResposta alterarCategoria(
            Long usuarioId,
            Long documentoId,
            AlterarCategoriaDocumentoRequisicao req) {
        Usuario ator = consulta.buscarAtor(usuarioId);
        Documento documento = consulta.buscarDocumentoAutorizado(ator, documentoId);
        if (!PoliticaDocumentos.podeGerenciarMetadados(ator, documento)) {
            throw new AcessoNegadoException("Apenas Capitão ou Gestor autorizado pode alterar a categoria deste documento.");
        }
        CategoriaDocumento nova = categorias.findById(req.categoriaId())
                .orElseThrow(() -> new NaoEncontradoException("Categoria de documento não encontrada."));
        CategoriaDocumento anterior = documento.getCategoria();
        if (!anterior.getId().equals(nova.getId())) {
            documento.alterarCategoria(nova);
            consulta.registrarHistorico(
                    documento,
                    ator,
                    "ALTERACAO_CATEGORIA",
                    Map.of("categoriaId", anterior.getId(), "categoriaNome", anterior.getNome()),
                    Map.of("categoriaId", nova.getId(), "categoriaNome", nova.getNome()));
        }
        return consulta.montarDetalhe(documento, ator);
    }

    @Transactional
    public DocumentoDetalheResposta atualizarSubsistemasAssociados(
            Long usuarioId,
            Long documentoId,
            AtualizarSubsistemasDocumentoRequisicao req) {
        Usuario ator = consulta.buscarAtor(usuarioId);
        Documento documento = consulta.buscarDocumentoAutorizado(ator, documentoId);
        if (!PoliticaDocumentos.podeGerenciarMetadados(ator, documento)) {
            throw new AcessoNegadoException("Apenas Capitão ou Gestor autorizado pode gerenciar vínculos deste documento.");
        }
        Set<Long> anterioresIds = PoliticaDocumentos.idsSubsistemas(documento.getSubsistemasAssociados());
        List<Subsistema> novos = resolverSubsistemas(req.subsistemaIds());
        Set<Long> novosIds = PoliticaDocumentos.idsSubsistemas(novos);
        documento.atualizarSubsistemasAssociados(novos);
        consulta.registrarHistorico(
                documento,
                ator,
                "ATUALIZACAO_ASSOCIACOES",
                Map.of("subsistemasAssociadosIds", sortedList(anterioresIds)),
                Map.of("subsistemasAssociadosIds", sortedList(novosIds)));
        return consulta.montarDetalhe(documento, ator);
    }

    @Transactional
    public DocumentoDetalheResposta reclassificar(
            Long usuarioId,
            Long documentoId,
            ReclassificarDocumentoRequisicao req) {
        Usuario ator = consulta.buscarAtor(usuarioId);
        Documento documento = consulta.buscarDocumentoAutorizado(ator, documentoId);
        if (!PoliticaDocumentos.podeGerenciarMetadados(ator, documento)) {
            throw new AcessoNegadoException("Apenas Capitão ou Gestor autorizado pode reclassificar documentos.");
        }
        if (!PoliticaDocumentos.podeReclassificar(ator, documento, req.confidencialidade())) {
            throw new AcessoNegadoException(
                    "Apenas Capitão ou Gestor Financeiro pode reclassificar documentos de ou para Financeiro confidencial.");
        }

        List<Subsistema> subsistemasAutorizados = validarEscopoClassificacao(
                req.confidencialidade(), req.restritoASubsistemas(), req.subsistemasAutorizadosIds());

        Set<Long> atuaisIds = PoliticaDocumentos.idsSubsistemas(documento.getSubsistemasAutorizados());
        Set<Long> novosIds = PoliticaDocumentos.idsSubsistemas(subsistemasAutorizados);

        if (documento.getConfidencialidade() == req.confidencialidade()
                && documento.isRestritoASubsistemas() == req.restritoASubsistemas()
                && atuaisIds.equals(novosIds)) {
            throw new RegraDeNegocioException("A classificação informada já é a classificação atual do documento.");
        }

        boolean ampliaAcesso = PoliticaDocumentos.ehAmpliacaoDeAcesso(
                documento.getConfidencialidade(),
                documento.isRestritoASubsistemas(),
                atuaisIds,
                req.confidencialidade(),
                req.restritoASubsistemas(),
                novosIds);

        if (ampliaAcesso && !req.confirmouConferenciaConteudoEHistorico()) {
            throw new RegraDeNegocioException(
                    "Confira o conteúdo atual e o histórico antes de ampliar o acesso. Se apenas o conteúdo atual puder ser divulgado, cadastre uma cópia revisada mantendo o original restrito.",
                    Map.of("requerConfirmacaoAmpliacaoAcesso", true));
        }

        Map<String, Object> dadosAnteriores = snapshotClassificacao(
                documento.getConfidencialidade(), documento.isRestritoASubsistemas(), atuaisIds, null);
        Map<String, Object> dadosNovos = snapshotClassificacao(
                req.confidencialidade(), req.restritoASubsistemas(), novosIds, normalizar(req.motivo()));

        documento.reclassificar(req.confidencialidade(), req.restritoASubsistemas(), subsistemasAutorizados);
        consulta.registrarHistorico(documento, ator, "RECLASSIFICACAO", dadosAnteriores, dadosNovos);
        return consulta.montarDetalhe(documento, ator);
    }

    public List<Subsistema> validarEscopoClassificacao(
            ConfidencialidadeDocumento confidencialidade,
            boolean restritoASubsistemas,
            Collection<Long> subsistemasAutorizadosIds) {
        if (restritoASubsistemas && confidencialidade != ConfidencialidadeDocumento.COMUM) {
            throw new RegraDeNegocioException(
                    "Restrição por Subsistemas se aplica apenas à classificação COMUM.");
        }
        Set<Long> ids = subsistemasAutorizadosIds == null
                ? Set.of()
                : new LinkedHashSet<>(subsistemasAutorizadosIds);
        if (restritoASubsistemas && ids.isEmpty()) {
            throw new RegraDeNegocioException(
                    "Informe ao menos um Subsistema autorizado para documento COMUM restrito.");
        }
        if (!restritoASubsistemas) {
            return List.of();
        }
        return resolverSubsistemas(ids);
    }

    public List<Subsistema> resolverSubsistemas(Collection<Long> idsSolicitados) {
        if (idsSolicitados == null || idsSolicitados.isEmpty()) {
            return List.of();
        }
        Set<Long> unicos = new LinkedHashSet<>(idsSolicitados);
        List<Subsistema> encontrados = subsistemas.findAllById(unicos);
        if (encontrados.size() != unicos.size()) {
            throw new RegraDeNegocioException("Um ou mais Subsistemas informados não existem.");
        }
        return encontrados;
    }

    private static Map<String, Object> snapshotClassificacao(
            ConfidencialidadeDocumento conf,
            boolean restrito,
            Set<Long> autorizadosIds,
            String motivo) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("confidencialidade", conf.name());
        map.put("restritoASubsistemas", restrito);
        map.put("subsistemasAutorizadosIds", sortedList(autorizadosIds));
        if (motivo != null) {
            map.put("motivo", motivo);
        }
        return map;
    }

    private static List<Long> sortedList(Set<Long> ids) {
        return ids.stream().sorted().toList();
    }

    public static String normalizar(String texto) {
        if (texto == null) {
            return null;
        }
        String limpo = texto.trim();
        return limpo.isEmpty() ? null : limpo;
    }
}
