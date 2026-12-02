package com.procobajaerp.backend.documentacao.service;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.procobajaerp.backend.documentacao.domain.CategoriaDocumento;
import com.procobajaerp.backend.documentacao.domain.ConfidencialidadeDocumento;
import com.procobajaerp.backend.documentacao.domain.Documento;
import com.procobajaerp.backend.documentacao.domain.PoliticaDocumentos;
import com.procobajaerp.backend.documentacao.domain.VersaoDocumento;
import com.procobajaerp.backend.documentacao.drive.DriveArmazenamentoPort;
import com.procobajaerp.backend.documentacao.drive.DriveIndisponivelException;
import com.procobajaerp.backend.documentacao.dto.DocumentoDetalheResposta;
import com.procobajaerp.backend.documentacao.dto.EnvioDocumentoMetadadosRequisicao;
import com.procobajaerp.backend.documentacao.dto.ImportarDocumentoRequisicao;
import com.procobajaerp.backend.documentacao.dto.ItemPastaDriveResposta;
import com.procobajaerp.backend.documentacao.repository.CategoriaDocumentoRepository;
import com.procobajaerp.backend.documentacao.repository.DocumentoRepository;
import com.procobajaerp.backend.documentacao.repository.VersaoDocumentoRepository;
import com.procobajaerp.backend.equipe.domain.Subsistema;
import com.procobajaerp.backend.equipe.domain.Usuario;
import com.procobajaerp.backend.shared.AcessoNegadoException;
import com.procobajaerp.backend.shared.ConflitoException;
import com.procobajaerp.backend.shared.NaoEncontradoException;
import com.procobajaerp.backend.shared.RegraDeNegocioException;

@Service
public class DocumentoEnvioImportacaoService {

    private final DocumentoConsultaService consulta;
    private final CategoriaClassificacaoDocumentoService classificacao;
    private final CategoriaDocumentoRepository categorias;
    private final DocumentoRepository documentos;
    private final VersaoDocumentoRepository versoes;
    private final DriveArmazenamentoPort drive;
    private final RelogioDocumentos relogio;

    public DocumentoEnvioImportacaoService(
            DocumentoConsultaService consulta,
            CategoriaClassificacaoDocumentoService classificacao,
            CategoriaDocumentoRepository categorias,
            DocumentoRepository documentos,
            VersaoDocumentoRepository versoes,
            DriveArmazenamentoPort drive,
            RelogioDocumentos relogio) {
        this.consulta = consulta;
        this.classificacao = classificacao;
        this.categorias = categorias;
        this.documentos = documentos;
        this.versoes = versoes;
        this.drive = drive;
        this.relogio = relogio;
    }

    @Transactional
    public DocumentoDetalheResposta enviar(
            Long usuarioId,
            MultipartFile arquivo,
            EnvioDocumentoMetadadosRequisicao meta) {
        Usuario ator = consulta.buscarAtor(usuarioId);
        return enviarNovoArquivo(ator, arquivo, meta, null);
    }

    @Transactional
    public DocumentoDetalheResposta criarCopiaRevisada(
            Long usuarioId,
            Long documentoOriginalId,
            MultipartFile arquivo,
            EnvioDocumentoMetadadosRequisicao meta) {
        Usuario ator = consulta.buscarAtor(usuarioId);
        Documento original = consulta.buscarDocumentoAutorizado(ator, documentoOriginalId);
        return enviarNovoArquivo(ator, arquivo, meta, original.getId());
    }

    @Transactional(readOnly = true)
    public List<ItemPastaDriveResposta> listarPastaDrive(Long usuarioId, String pastaId) {
        Usuario ator = consulta.buscarAtor(usuarioId);
        if (!PoliticaDocumentos.ehGestaoSuperior(ator)) {
            throw new AcessoNegadoException("Apenas Capitão ou Gestor pode consultar arquivos do Drive para importação.");
        }
        return drive.listarArquivosPasta(pastaId).stream()
                .map(arq -> {
                    Long docExistenteId = documentos.findByDriveFileId(arq.driveFileId())
                            .map(Documento::getId)
                            .orElse(null);
                    return new ItemPastaDriveResposta(
                            arq.driveFileId(),
                            arq.pastaId(),
                            arq.nome(),
                            arq.mimeType(),
                            arq.tamanhoBytes(),
                            arq.criadoEm(),
                            docExistenteId != null,
                            docExistenteId);
                })
                .toList();
    }

    @Transactional
    public DocumentoDetalheResposta importar(Long usuarioId, ImportarDocumentoRequisicao req) {
        Usuario ator = consulta.buscarAtor(usuarioId);
        if (!PoliticaDocumentos.ehGestaoSuperior(ator)) {
            throw new AcessoNegadoException("Apenas Capitão ou Gestor pode importar documentos do Drive.");
        }
        if (req.confidencialidade() == ConfidencialidadeDocumento.FINANCEIRO_CONFIDENCIAL
                && !PoliticaDocumentos.podeGerenciarFinanceiroConfidencial(ator)) {
            throw new AcessoNegadoException(
                    "Apenas Capitão ou Gestor Financeiro pode importar documentos financeiros confidenciais.");
        }

        documentos.findByDriveFileId(req.driveFileId().trim()).ifPresent(existente -> {
            throw new ConflitoException(
                    "Este arquivo do Drive já está cadastrado no ERP.",
                    Map.of("documentoId", existente.getId()));
        });

        CategoriaDocumento categoria = buscarCategoria(req.categoriaId());
        List<Subsistema> autorizados = classificacao.validarEscopoClassificacao(
                req.confidencialidade(), req.restritoASubsistemas(), req.subsistemasAutorizadosIds());
        List<Subsistema> associados = classificacao.resolverSubsistemas(req.subsistemasAssociadosIds());

        if (req.confidencialidade() != ConfidencialidadeDocumento.COMUM) {
            DriveArmazenamentoPort.VerificacaoCompartilhamentoDrive verificacao = drive
                    .verificarCompartilhamento(req.driveFileId().trim(), req.confidencialidade());
            if (!verificacao.compativel()) {
                throw new RegraDeNegocioException(
                        verificacao.motivoIncompatibilidade(),
                        Map.of(
                                "compartilhamentoIncompativel", true,
                                "escopoEfetivo", verificacao.escopoEfetivo()));
            }
        }

        DriveArmazenamentoPort.ArquivoDrive metaDrive = drive.obterMetadados(req.driveFileId().trim());
        List<DriveArmazenamentoPort.VersaoDrive> versoesDrive = drive.listarVersoes(metaDrive.driveFileId());

        String nomeFinal = resolverNome(req.nome(), metaDrive.nome());
        Documento doc = new Documento(
                metaDrive.driveFileId(),
                nomeFinal,
                metaDrive.mimeType(),
                metaDrive.tamanhoBytes(),
                categoria,
                req.confidencialidade(),
                req.restritoASubsistemas(),
                ator,
                metaDrive.criadoEm(),
                relogio.agora(),
                associados,
                autorizados);
        documentos.saveAndFlush(doc);

        String obs = CategoriaClassificacaoDocumentoService.normalizar(req.observacoes());
        for (DriveArmazenamentoPort.VersaoDrive v : versoesDrive) {
            versoes.save(new VersaoDocumento(
                    doc,
                    v.driveRevisionId(),
                    v.rotuloVersao(),
                    v.modificadaEm(),
                    ator,
                    obs,
                    relogio.agora(),
                    ator));
        }

        Map<String, Object> dadosNovos = new LinkedHashMap<>();
        dadosNovos.put("driveFileId", doc.getDriveFileId());
        dadosNovos.put("confidencialidade", doc.getConfidencialidade().name());
        dadosNovos.put("restritoASubsistemas", doc.isRestritoASubsistemas());
        consulta.registrarHistorico(doc, ator, "IMPORTACAO", null, dadosNovos);

        return consulta.montarDetalhe(doc, ator);
    }

    private DocumentoDetalheResposta enviarNovoArquivo(
            Usuario ator,
            MultipartFile arquivo,
            EnvioDocumentoMetadadosRequisicao meta,
            Long documentoOriginalId) {
        if (arquivo == null || arquivo.isEmpty()) {
            throw new RegraDeNegocioException("Selecione um arquivo não vazio para envio.");
        }
        if (!PoliticaDocumentos.podeEnviarNaClassificacao(
                ator, meta.confidencialidade(), meta.restritoASubsistemas(), meta.subsistemasAutorizadosIds())) {
            throw new AcessoNegadoException("Você não possui permissão para enviar nesta classificação de acesso.");
        }

        CategoriaDocumento categoria = buscarCategoria(meta.categoriaId());
        List<Subsistema> autorizados = classificacao.validarEscopoClassificacao(
                meta.confidencialidade(), meta.restritoASubsistemas(), meta.subsistemasAutorizadosIds());
        List<Subsistema> associados = classificacao.resolverSubsistemas(meta.subsistemasAssociadosIds());

        byte[] bytes = lerBytes(arquivo);
        String nomeArquivo = resolverNome(meta.nome(), arquivo.getOriginalFilename());
        String mimeType = arquivo.getContentType() == null || arquivo.getContentType().isBlank()
                ? "application/octet-stream"
                : arquivo.getContentType();

        DriveArmazenamentoPort.ResultadoEnvioDrive enviado = drive.enviarArquivo(
                nomeArquivo, mimeType, bytes, meta.confidencialidade());

        Documento doc = new Documento(
                enviado.driveFileId(),
                nomeArquivo,
                enviado.mimeType(),
                enviado.tamanhoBytes(),
                categoria,
                meta.confidencialidade(),
                meta.restritoASubsistemas(),
                ator,
                enviado.criadoEm(),
                relogio.agora(),
                associados,
                autorizados);
        documentos.saveAndFlush(doc);

        String rotulo = CategoriaClassificacaoDocumentoService.normalizar(meta.rotuloVersao());
        versoes.save(new VersaoDocumento(
                doc,
                enviado.driveRevisionId(),
                rotulo == null ? "v1" : rotulo,
                enviado.criadoEm(),
                ator,
                CategoriaClassificacaoDocumentoService.normalizar(meta.observacoes()),
                relogio.agora(),
                ator));

        Map<String, Object> dadosNovos = new LinkedHashMap<>();
        dadosNovos.put("driveFileId", doc.getDriveFileId());
        dadosNovos.put("confidencialidade", doc.getConfidencialidade().name());
        dadosNovos.put("restritoASubsistemas", doc.isRestritoASubsistemas());
        if (documentoOriginalId != null) {
            dadosNovos.put("documentoOriginalId", documentoOriginalId);
        }
        consulta.registrarHistorico(
                doc,
                ator,
                documentoOriginalId != null ? "COPIA_REVISADA" : "ENVIO",
                null,
                dadosNovos);

        return consulta.montarDetalhe(doc, ator);
    }

    private CategoriaDocumento buscarCategoria(Long categoriaId) {
        return categorias.findById(categoriaId)
                .orElseThrow(() -> new NaoEncontradoException("Categoria de documento não encontrada."));
    }

    private static byte[] lerBytes(MultipartFile arquivo) {
        try {
            return arquivo.getBytes();
        } catch (IOException ex) {
            throw new DriveIndisponivelException("Não foi possível ler o conteúdo do arquivo enviado.");
        }
    }

    private static String resolverNome(String nomeInformado, String fallback) {
        String limpo = CategoriaClassificacaoDocumentoService.normalizar(nomeInformado);
        if (limpo != null) {
            return limpo;
        }
        String alt = CategoriaClassificacaoDocumentoService.normalizar(fallback);
        return alt == null ? "documento-sem-nome" : alt;
    }
}
