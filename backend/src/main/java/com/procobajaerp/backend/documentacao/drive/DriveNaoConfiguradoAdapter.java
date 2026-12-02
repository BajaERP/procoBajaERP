package com.procobajaerp.backend.documentacao.drive;

import java.util.List;

import com.procobajaerp.backend.documentacao.domain.ConfidencialidadeDocumento;

/**
 * Implementação segura utilizada quando as credenciais ou o Drive compartilhado não estão configurados no ambiente.
 */
public class DriveNaoConfiguradoAdapter implements DriveArmazenamentoPort {

    private static final String MENSAGEM =
            "A integração com o Google Drive compartilhado não está configurada neste ambiente.";

    @Override
    public List<ArquivoDrive> listarArquivosPasta(String pastaId) {
        throw new DriveIndisponivelException(MENSAGEM);
    }

    @Override
    public ArquivoDrive obterMetadados(String driveFileId) {
        throw new DriveIndisponivelException(MENSAGEM);
    }

    @Override
    public VerificacaoCompartilhamentoDrive verificarCompartilhamento(
            String driveFileId,
            ConfidencialidadeDocumento classificacaoPretendida) {
        throw new DriveIndisponivelException(MENSAGEM);
    }

    @Override
    public ResultadoEnvioDrive enviarArquivo(
            String nome,
            String mimeType,
            byte[] conteudo,
            ConfidencialidadeDocumento classificacao) {
        throw new DriveIndisponivelException(MENSAGEM);
    }

    @Override
    public VersaoDrive publicarNovaVersao(
            String driveFileId,
            String nome,
            String mimeType,
            byte[] conteudo,
            String rotuloVersao) {
        throw new DriveIndisponivelException(MENSAGEM);
    }

    @Override
    public List<VersaoDrive> listarVersoes(String driveFileId) {
        throw new DriveIndisponivelException(MENSAGEM);
    }

    @Override
    public ConteudoVersaoDrive baixarVersao(String driveFileId, String driveRevisionId) {
        throw new DriveIndisponivelException(MENSAGEM);
    }

    @Override
    public void enviarParaLixeira(String driveFileId) {
        throw new DriveIndisponivelException(MENSAGEM);
    }

    @Override
    public void restaurarDaLixeira(String driveFileId) {
        throw new DriveIndisponivelException(MENSAGEM);
    }
}
