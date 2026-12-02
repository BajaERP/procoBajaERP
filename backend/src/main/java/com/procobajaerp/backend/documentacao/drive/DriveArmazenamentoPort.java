package com.procobajaerp.backend.documentacao.drive;

import java.time.OffsetDateTime;
import java.util.List;

import com.procobajaerp.backend.documentacao.domain.ConfidencialidadeDocumento;

/**
 * Porta entre a camada de Documentação do ERP e o armazenamento compartilhado no Google Drive.
 */
public interface DriveArmazenamentoPort {

    List<ArquivoDrive> listarArquivosPasta(String pastaId);

    ArquivoDrive obterMetadados(String driveFileId);

    VerificacaoCompartilhamentoDrive verificarCompartilhamento(
            String driveFileId,
            ConfidencialidadeDocumento classificacaoPretendida);

    ResultadoEnvioDrive enviarArquivo(
            String nome,
            String mimeType,
            byte[] conteudo,
            ConfidencialidadeDocumento classificacao);

    VersaoDrive publicarNovaVersao(
            String driveFileId,
            String nome,
            String mimeType,
            byte[] conteudo,
            String rotuloVersao);

    List<VersaoDrive> listarVersoes(String driveFileId);

    ConteudoVersaoDrive baixarVersao(String driveFileId, String driveRevisionId);

    void enviarParaLixeira(String driveFileId);

    void restaurarDaLixeira(String driveFileId);

    record ArquivoDrive(
            String driveFileId,
            String pastaId,
            String nome,
            String mimeType,
            Long tamanhoBytes,
            OffsetDateTime criadoEm,
            boolean naLixeira) {
    }

    record VerificacaoCompartilhamentoDrive(
            boolean compativel,
            String escopoEfetivo,
            String motivoIncompatibilidade) {
    }

    record VersaoDrive(
            String driveRevisionId,
            String rotuloVersao,
            OffsetDateTime modificadaEm,
            Long tamanhoBytes,
            boolean disponivelParaDownload) {
    }

    record ResultadoEnvioDrive(
            String driveFileId,
            String driveRevisionId,
            String mimeType,
            Long tamanhoBytes,
            OffsetDateTime criadoEm) {
    }

    record ConteudoVersaoDrive(
            String nomeArquivo,
            String mimeType,
            byte[] bytes) {
    }
}
