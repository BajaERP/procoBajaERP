package com.procobajaerp.backend.documentacao.service;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.procobajaerp.backend.documentacao.domain.Documento;
import com.procobajaerp.backend.documentacao.domain.PoliticaDocumentos;
import com.procobajaerp.backend.documentacao.domain.VersaoDocumento;
import com.procobajaerp.backend.documentacao.drive.DriveArmazenamentoPort;
import com.procobajaerp.backend.documentacao.drive.DriveIndisponivelException;
import com.procobajaerp.backend.documentacao.drive.VersaoIndisponivelNoDriveException;
import com.procobajaerp.backend.documentacao.dto.DocumentoDetalheResposta;
import com.procobajaerp.backend.documentacao.dto.PublicarVersaoDocumentoRequisicao;
import com.procobajaerp.backend.documentacao.dto.VersaoDocumentoDisponibilidadeResposta;
import com.procobajaerp.backend.documentacao.repository.VersaoDocumentoRepository;
import com.procobajaerp.backend.equipe.domain.Usuario;
import com.procobajaerp.backend.shared.AcessoNegadoException;
import com.procobajaerp.backend.shared.NaoEncontradoException;
import com.procobajaerp.backend.shared.RegraDeNegocioException;

@Service
public class DocumentoVersaoService {

    private static final String MENSAGEM_INDISPONIVEL = "Versão indisponível no Drive";

    private final DocumentoConsultaService consulta;
    private final VersaoDocumentoRepository versoes;
    private final DriveArmazenamentoPort drive;
    private final RelogioDocumentos relogio;

    public DocumentoVersaoService(
            DocumentoConsultaService consulta,
            VersaoDocumentoRepository versoes,
            DriveArmazenamentoPort drive,
            RelogioDocumentos relogio) {
        this.consulta = consulta;
        this.versoes = versoes;
        this.drive = drive;
        this.relogio = relogio;
    }

    @Transactional
    public DocumentoDetalheResposta publicarNovaVersao(
            Long usuarioId,
            Long documentoId,
            MultipartFile arquivo,
            PublicarVersaoDocumentoRequisicao req) {
        Usuario ator = consulta.buscarAtor(usuarioId);
        Documento documento = consulta.buscarDocumentoAutorizado(ator, documentoId);
        if (!documento.isAtivo()) {
            throw new RegraDeNegocioException("Documentos na lixeira não aceitam publicação de novas versões.");
        }
        if (!PoliticaDocumentos.podePublicarVersao(ator, documento)) {
            throw new AcessoNegadoException(
                    "Apenas o autor do envio com acesso ativo, Capitão ou Gestor autorizado pode publicar nova versão.");
        }
        if (arquivo == null || arquivo.isEmpty()) {
            throw new RegraDeNegocioException("Selecione um arquivo não vazio para a nova versão.");
        }

        byte[] bytes = lerBytes(arquivo);
        String mimeType = arquivo.getContentType() == null || arquivo.getContentType().isBlank()
                ? documento.getMimeType()
                : arquivo.getContentType();
        String rotulo = req == null ? null : CategoriaClassificacaoDocumentoService.normalizar(req.rotuloVersao());
        String obs = req == null ? null : CategoriaClassificacaoDocumentoService.normalizar(req.observacoes());

        DriveArmazenamentoPort.VersaoDrive publicada = drive.publicarNovaVersao(
                documento.getDriveFileId(),
                documento.getNome(),
                mimeType,
                bytes,
                rotulo);

        versoes.saveAndFlush(new VersaoDocumento(
                documento,
                publicada.driveRevisionId(),
                publicada.rotuloVersao(),
                publicada.modificadaEm(),
                ator,
                obs,
                relogio.agora(),
                ator));
        documento.registrarNovaVersao(mimeType, publicada.tamanhoBytes(), relogio.agora());

        Map<String, Object> dadosNovos = new LinkedHashMap<>();
        dadosNovos.put("driveRevisionId", publicada.driveRevisionId());
        dadosNovos.put("rotuloVersao", publicada.rotuloVersao());
        consulta.registrarHistorico(documento, ator, "NOVA_VERSAO", null, dadosNovos);

        return consulta.montarDetalhe(documento, ator);
    }

    @Transactional
    public List<VersaoDocumentoDisponibilidadeResposta> listarVersoes(Long usuarioId, Long documentoId) {
        Usuario ator = consulta.buscarAtor(usuarioId);
        Documento documento = consulta.buscarDocumentoAutorizado(ator, documentoId);

        List<DriveArmazenamentoPort.VersaoDrive> noDrive = drive.listarVersoes(documento.getDriveFileId());
        List<VersaoDocumento> existentes = versoes.listarPorDocumento(documento.getId());
        Set<String> revisionIdsConhecidos = existentes.stream()
                .map(VersaoDocumento::getDriveRevisionId)
                .filter(id -> id != null && !id.isBlank())
                .collect(Collectors.toSet());

        boolean sincronizouNovas = false;
        for (DriveArmazenamentoPort.VersaoDrive v : noDrive) {
            if (v.driveRevisionId() != null && !revisionIdsConhecidos.contains(v.driveRevisionId())) {
                versoes.save(new VersaoDocumento(
                        documento,
                        v.driveRevisionId(),
                        v.rotuloVersao(),
                        v.modificadaEm(),
                        null,
                        "Sincronizada do histórico do Drive",
                        relogio.agora(),
                        ator));
                revisionIdsConhecidos.add(v.driveRevisionId());
                sincronizouNovas = true;
            }
        }
        if (sincronizouNovas) {
            versoes.flush();
            existentes = versoes.listarPorDocumento(documento.getId());
        }

        Map<String, DriveArmazenamentoPort.VersaoDrive> mapaDrive = noDrive.stream()
                .filter(v -> v.driveRevisionId() != null)
                .collect(Collectors.toMap(
                        DriveArmazenamentoPort.VersaoDrive::driveRevisionId,
                        Function.identity(),
                        (a, b) -> a));

        return existentes.stream()
                .map(v -> {
                    DriveArmazenamentoPort.VersaoDrive itemDrive = v.getDriveRevisionId() == null
                            ? null
                            : mapaDrive.get(v.getDriveRevisionId());
                    boolean disponivel = itemDrive != null && itemDrive.disponivelParaDownload();
                    return new VersaoDocumentoDisponibilidadeResposta(
                            v.getId(),
                            v.getDriveRevisionId(),
                            v.getRotuloVersao(),
                            v.getModificadoNoDriveEm(),
                            DocumentoConsultaService.resumoUsuario(v.getModificadoPor()),
                            v.getRegistradaNoErpEm(),
                            DocumentoConsultaService.resumoUsuario(v.getRegistradaPor()),
                            v.getObservacoes(),
                            disponivel,
                            disponivel ? null : MENSAGEM_INDISPONIVEL);
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public DriveArmazenamentoPort.ConteudoVersaoDrive baixarVersao(
            Long usuarioId,
            Long documentoId,
            Long versaoId) {
        Usuario ator = consulta.buscarAtor(usuarioId);
        Documento documento = consulta.buscarDocumentoAutorizado(ator, documentoId);
        VersaoDocumento versao = versoes.buscarPorIdEDocumento(versaoId, documento.getId())
                .orElseThrow(() -> new NaoEncontradoException("Versão do documento não encontrada."));
        if (versao.getDriveRevisionId() == null || versao.getDriveRevisionId().isBlank()) {
            throw new VersaoIndisponivelNoDriveException();
        }
        return drive.baixarVersao(documento.getDriveFileId(), versao.getDriveRevisionId());
    }

    @Transactional(readOnly = true)
    public DriveArmazenamentoPort.ConteudoVersaoDrive baixarConteudoAtual(Long usuarioId, Long documentoId) {
        Usuario ator = consulta.buscarAtor(usuarioId);
        Documento documento = consulta.buscarDocumentoAutorizado(ator, documentoId);
        List<VersaoDocumento> lista = versoes.listarPorDocumento(documento.getId());
        String revId = lista.isEmpty() ? null : lista.getFirst().getDriveRevisionId();
        return drive.baixarVersao(documento.getDriveFileId(), revId);
    }

    private static byte[] lerBytes(MultipartFile arquivo) {
        try {
            return arquivo.getBytes();
        } catch (IOException ex) {
            throw new DriveIndisponivelException("Não foi possível ler os bytes do arquivo enviado.");
        }
    }
}
