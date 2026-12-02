package com.procobajaerp.backend.documentacao.service;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.procobajaerp.backend.documentacao.domain.Documento;
import com.procobajaerp.backend.documentacao.domain.PoliticaDocumentos;
import com.procobajaerp.backend.documentacao.domain.SolicitacaoExclusaoDocumento;
import com.procobajaerp.backend.documentacao.domain.StatusExclusaoDocumento;
import com.procobajaerp.backend.documentacao.drive.DriveArmazenamentoPort;
import com.procobajaerp.backend.documentacao.drive.DriveIndisponivelException;
import com.procobajaerp.backend.documentacao.dto.DecidirExclusaoDocumentoRequisicao;
import com.procobajaerp.backend.documentacao.dto.DecisaoExclusaoDocumento;
import com.procobajaerp.backend.documentacao.dto.DocumentoDetalheResposta;
import com.procobajaerp.backend.documentacao.dto.SolicitacaoExclusaoDocumentoResposta;
import com.procobajaerp.backend.documentacao.dto.SolicitarExclusaoDocumentoRequisicao;
import com.procobajaerp.backend.documentacao.repository.DocumentoRepository;
import com.procobajaerp.backend.documentacao.repository.SolicitacaoExclusaoDocumentoRepository;
import com.procobajaerp.backend.equipe.domain.Usuario;
import com.procobajaerp.backend.shared.AcessoNegadoException;
import com.procobajaerp.backend.shared.ConflitoException;
import com.procobajaerp.backend.shared.NaoEncontradoException;
import com.procobajaerp.backend.shared.RegraDeNegocioException;

@Service
public class DocumentoExclusaoService {

    private final DocumentoConsultaService consulta;
    private final DocumentoRepository documentos;
    private final SolicitacaoExclusaoDocumentoRepository solicitacoes;
    private final DriveArmazenamentoPort drive;
    private final RelogioDocumentos relogio;
    private final TransactionTemplate tx;

    public DocumentoExclusaoService(
            DocumentoConsultaService consulta,
            DocumentoRepository documentos,
            SolicitacaoExclusaoDocumentoRepository solicitacoes,
            DriveArmazenamentoPort drive,
            RelogioDocumentos relogio,
            PlatformTransactionManager txManager) {
        this.consulta = consulta;
        this.documentos = documentos;
        this.solicitacoes = solicitacoes;
        this.drive = drive;
        this.relogio = relogio;
        this.tx = new TransactionTemplate(txManager);
    }

    @Transactional
    public SolicitacaoExclusaoDocumentoResposta solicitar(
            Long usuarioId,
            Long documentoId,
            SolicitarExclusaoDocumentoRequisicao req) {
        Usuario ator = consulta.buscarAtor(usuarioId);
        Documento documento = consulta.buscarDocumentoAutorizado(ator, documentoId);
        if (!documento.isAtivo()) {
            throw new RegraDeNegocioException("Este documento já se encontra na lixeira.");
        }
        if (!PoliticaDocumentos.podeSolicitarExclusao(ator, documento)) {
            throw new AcessoNegadoException(
                    "Você só pode solicitar a exclusão de documentos ativos dentro do seu contexto.");
        }
        if (solicitacoes.existsByDocumentoIdAndStatus(documento.getId(), StatusExclusaoDocumento.PENDENTE)) {
            throw new ConflitoException("Já existe uma solicitação de exclusão pendente para este documento.");
        }

        String motivo = CategoriaClassificacaoDocumentoService.normalizar(req.motivo());
        SolicitacaoExclusaoDocumento criada = solicitacoes.saveAndFlush(new SolicitacaoExclusaoDocumento(
                documento, ator, motivo, relogio.agora()));
        consulta.registrarHistorico(
                documento,
                ator,
                "SOLICITACAO_EXCLUSAO",
                null,
                Map.of("solicitacaoId", criada.getId(), "motivo", motivo));
        return resposta(criada);
    }

    @Transactional(readOnly = true)
    public List<SolicitacaoExclusaoDocumentoResposta> listarPorDocumento(Long usuarioId, Long documentoId) {
        Usuario ator = consulta.buscarAtor(usuarioId);
        Documento documento = consulta.buscarDocumentoAutorizado(ator, documentoId);
        return solicitacoes.listarPorDocumento(documento.getId()).stream()
                .map(DocumentoExclusaoService::resposta)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SolicitacaoExclusaoDocumentoResposta> listarVisiveis(Long usuarioId) {
        Usuario ator = consulta.buscarAtor(usuarioId);
        return solicitacoes.listarTodasCompletas().stream()
                .filter(s -> PoliticaDocumentos.podeConsultar(ator, s.getDocumento()))
                .map(DocumentoExclusaoService::resposta)
                .toList();
    }

    public SolicitacaoExclusaoDocumentoResposta decidir(
            Long usuarioId,
            Long solicitacaoId,
            DecidirExclusaoDocumentoRequisicao req) {
        DecisaoPreparada preparada = tx.execute(status -> {
            Usuario ator = consulta.buscarAtor(usuarioId);
            SolicitacaoExclusaoDocumento sol = solicitacoes.buscarCompleta(solicitacaoId)
                    .orElseThrow(() -> new NaoEncontradoException("Solicitação de exclusão não encontrada."));
            Documento doc = sol.getDocumento();
            if (!PoliticaDocumentos.podeConsultar(ator, doc)) {
                throw new NaoEncontradoException("Solicitação de exclusão não encontrada.");
            }
            if (!PoliticaDocumentos.podeDecidirExclusao(ator, doc)) {
                throw new AcessoNegadoException("Seu Perfil não permite decidir a exclusão deste documento.");
            }
            if (sol.getStatus() != StatusExclusaoDocumento.PENDENTE) {
                throw new RegraDeNegocioException("Esta solicitação já foi analisada anteriormente.");
            }
            if (!doc.isAtivo()) {
                throw new RegraDeNegocioException("O documento já se encontra na lixeira.");
            }

            OffsetDateTime agora = relogio.agora();
            String justificativa = CategoriaClassificacaoDocumentoService.normalizar(req.justificativa());
            if (req.decisao() == DecisaoExclusaoDocumento.REPROVAR) {
                sol.reprovar(ator, justificativa, agora);
                consulta.registrarHistorico(
                        doc,
                        ator,
                        "EXCLUSAO_REPROVADA",
                        null,
                        Map.of("solicitacaoId", sol.getId()));
                return new DecisaoPreparada(resposta(sol), null, null);
            }

            sol.aprovar(ator, justificativa, agora);
            consulta.registrarHistorico(
                    doc,
                    ator,
                    "EXCLUSAO_APROVADA",
                    null,
                    Map.of("solicitacaoId", sol.getId()));
            return new DecisaoPreparada(null, sol.getId(), doc.getDriveFileId());
        });

        if (preparada.respostaFinal() != null) {
            return preparada.respostaFinal();
        }
        return executarEnvioALixeiraNoDrive(usuarioId, preparada.solicitacaoId(), preparada.driveFileId());
    }

    public SolicitacaoExclusaoDocumentoResposta tentarExecucao(Long usuarioId, Long solicitacaoId) {
        String driveFileId = tx.execute(status -> {
            Usuario ator = consulta.buscarAtor(usuarioId);
            SolicitacaoExclusaoDocumento sol = solicitacoes.buscarCompleta(solicitacaoId)
                    .orElseThrow(() -> new NaoEncontradoException("Solicitação de exclusão não encontrada."));
            Documento doc = sol.getDocumento();
            if (!PoliticaDocumentos.podeConsultar(ator, doc)) {
                throw new NaoEncontradoException("Solicitação de exclusão não encontrada.");
            }
            if (!PoliticaDocumentos.podeDecidirExclusao(ator, doc)) {
                throw new AcessoNegadoException("Seu Perfil não permite executar esta exclusão.");
            }
            if (sol.getStatus() != StatusExclusaoDocumento.APROVADA) {
                throw new RegraDeNegocioException(
                        "Apenas solicitações aprovadas pendentes de confirmação no Drive podem ser reexecutadas.");
            }
            if (!doc.isAtivo()) {
                throw new RegraDeNegocioException("O documento já foi enviado à lixeira.");
            }
            return doc.getDriveFileId();
        });
        return executarEnvioALixeiraNoDrive(usuarioId, solicitacaoId, driveFileId);
    }

    public DocumentoDetalheResposta restaurar(Long usuarioId, Long documentoId) {
        String driveFileId = tx.execute(status -> {
            Usuario ator = consulta.buscarAtor(usuarioId);
            Documento documento = consulta.buscarDocumentoAutorizado(ator, documentoId);
            if (!PoliticaDocumentos.podeDecidirExclusao(ator, documento)) {
                throw new AcessoNegadoException("Seu Perfil não permite restaurar este documento.");
            }
            if (documento.isAtivo() || documento.getEnviadoALixeiraEm() == null) {
                throw new RegraDeNegocioException("Apenas documentos na lixeira podem ser restaurados.");
            }
            return documento.getDriveFileId();
        });

        drive.restaurarDaLixeira(driveFileId);

        return tx.execute(status -> {
            Usuario ator = consulta.buscarAtor(usuarioId);
            Documento documento = documentos.buscarCompleto(documentoId)
                    .orElseThrow(() -> new NaoEncontradoException("Documento não encontrado."));
            OffsetDateTime agora = relogio.agora();
            documento.restaurar(agora);
            consulta.registrarHistorico(
                    documento,
                    ator,
                    "RESTAURACAO",
                    Map.of("ativo", false),
                    Map.of("ativo", true));
            return consulta.montarDetalhe(documento, ator);
        });
    }

    private SolicitacaoExclusaoDocumentoResposta executarEnvioALixeiraNoDrive(
            Long usuarioId,
            Long solicitacaoId,
            String driveFileId) {
        try {
            drive.enviarParaLixeira(driveFileId);
        } catch (DriveIndisponivelException ex) {
            tx.executeWithoutResult(status -> {
                Usuario ator = consulta.buscarAtor(usuarioId);
                SolicitacaoExclusaoDocumento sol = solicitacoes.buscarCompleta(solicitacaoId)
                        .orElseThrow(() -> new NaoEncontradoException("Solicitação não encontrada."));
                consulta.registrarHistorico(
                        sol.getDocumento(),
                        ator,
                        "EXCLUSAO_FALHA_DRIVE",
                        null,
                        Map.of("solicitacaoId", solicitacaoId, "erro", ex.getMessage()));
            });
            throw new DriveIndisponivelException(
                    "O Google Drive não confirmou o envio à lixeira no momento. O documento permanece ativo e você pode tentar novamente.",
                    Map.of("solicitacaoId", solicitacaoId, "statusSolicitacao", "APROVADA"));
        }

        return tx.execute(status -> {
            Usuario ator = consulta.buscarAtor(usuarioId);
            SolicitacaoExclusaoDocumento sol = solicitacoes.buscarCompleta(solicitacaoId)
                    .orElseThrow(() -> new NaoEncontradoException("Solicitação não encontrada."));
            Documento doc = sol.getDocumento();
            OffsetDateTime agora = relogio.agora();
            sol.confirmarNoDrive(agora);
            doc.enviarParaLixeira(agora);
            consulta.registrarHistorico(
                    doc,
                    ator,
                    "EXCLUSAO_CONFIRMADA",
                    Map.of("ativo", true),
                    Map.of("ativo", false, "solicitacaoId", solicitacaoId));
            return resposta(sol);
        });
    }

    private static SolicitacaoExclusaoDocumentoResposta resposta(SolicitacaoExclusaoDocumento s) {
        Documento doc = s.getDocumento();
        return new SolicitacaoExclusaoDocumentoResposta(
                s.getId(),
                doc.getId(),
                doc.getNome(),
                doc.getConfidencialidade(),
                doc.isAtivo(),
                s.getStatus(),
                s.getMotivo(),
                DocumentoConsultaService.resumoUsuario(s.getSolicitante()),
                s.getSolicitadaEm(),
                DocumentoConsultaService.resumoUsuario(s.getAnalisadaPor()),
                s.getAnalisadaEm(),
                s.getJustificativaDecisao(),
                s.getConfirmadaNoDriveEm());
    }

    private record DecisaoPreparada(
            SolicitacaoExclusaoDocumentoResposta respostaFinal,
            Long solicitacaoId,
            String driveFileId) {
    }
}
