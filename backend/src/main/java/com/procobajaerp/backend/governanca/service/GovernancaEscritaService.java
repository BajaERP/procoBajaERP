package com.procobajaerp.backend.governanca.service;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.procobajaerp.backend.equipe.domain.Usuario;
import com.procobajaerp.backend.equipe.service.CatalogoEquipeService;
import com.procobajaerp.backend.governanca.domain.DocumentoGovernanca;
import com.procobajaerp.backend.governanca.domain.HistoricoEdicaoGovernanca;
import com.procobajaerp.backend.governanca.domain.PoliticaGovernanca;
import com.procobajaerp.backend.governanca.domain.StatusVersaoGovernanca;
import com.procobajaerp.backend.governanca.domain.VersaoGovernanca;
import com.procobajaerp.backend.governanca.dto.AtualizarRascunhoGovernancaRequisicao;
import com.procobajaerp.backend.governanca.dto.CriarDocumentoGovernancaRequisicao;
import com.procobajaerp.backend.governanca.dto.CriarRascunhoGovernancaRequisicao;
import com.procobajaerp.backend.governanca.dto.DocumentoGovernancaDetalhe;
import com.procobajaerp.backend.governanca.dto.VersaoGovernancaDetalhe;
import com.procobajaerp.backend.governanca.repository.DocumentoGovernancaRepository;
import com.procobajaerp.backend.governanca.repository.HistoricoEdicaoGovernancaRepository;
import com.procobajaerp.backend.governanca.repository.VersaoGovernancaRepository;
import com.procobajaerp.backend.shared.AcessoNegadoException;
import com.procobajaerp.backend.shared.ConflitoException;
import com.procobajaerp.backend.shared.NaoEncontradoException;
import com.procobajaerp.backend.shared.RegraDeNegocioException;

@Service
@Transactional
public class GovernancaEscritaService {

    private final DocumentoGovernancaRepository documentos;
    private final VersaoGovernancaRepository versoes;
    private final HistoricoEdicaoGovernancaRepository historicos;
    private final CatalogoEquipeService equipe;
    private final RelogioGovernanca relogio;
    private final GovernancaConsultaService consultas;

    public GovernancaEscritaService(DocumentoGovernancaRepository documentos,
            VersaoGovernancaRepository versoes,
            HistoricoEdicaoGovernancaRepository historicos,
            CatalogoEquipeService equipe,
            RelogioGovernanca relogio,
            GovernancaConsultaService consultas) {
        this.documentos = documentos;
        this.versoes = versoes;
        this.historicos = historicos;
        this.equipe = equipe;
        this.relogio = relogio;
        this.consultas = consultas;
    }

    public DocumentoGovernancaDetalhe criarDocumento(Long atorId, CriarDocumentoGovernancaRequisicao dados) {
        Usuario ator = buscarAdmin(atorId, "Apenas Capitão ou Gestor pode criar Documentos de governança.");
        OffsetDateTime agora = relogio.agora();

        DocumentoGovernanca doc = new DocumentoGovernanca(
                dados.titulo().strip(),
                dados.tipo().strip(),
                normalizar(dados.descricao()),
                ator,
                agora);
        documentos.saveAndFlush(doc);

        VersaoGovernanca v1 = new VersaoGovernanca(doc, 1, dados.conteudo().strip(), ator, agora);
        versoes.saveAndFlush(v1);

        String resumo = normalizar(dados.resumoAlteracao());
        if (resumo == null) {
            resumo = "Criação do documento e primeiro rascunho.";
        }
        historicos.saveAndFlush(new HistoricoEdicaoGovernanca(v1.getId(), ator, resumo, agora));
        return consultas.buscarDocumento(atorId, doc.getId());
    }

    public VersaoGovernancaDetalhe criarRascunho(Long atorId, Long documentoId, CriarRascunhoGovernancaRequisicao dados) {
        Usuario ator = buscarAdmin(atorId, "Apenas Capitão ou Gestor pode criar Rascunhos.");
        documentos.travar(documentoId)
                .orElseThrow(() -> new NaoEncontradoException("Documento de governança não encontrado."));
        DocumentoGovernanca doc = documentos.buscarCompleto(documentoId)
                .orElseThrow(() -> new NaoEncontradoException("Documento de governança não encontrado."));

        List<VersaoGovernanca> existentes = versoes.listarDoDocumento(documentoId);
        if (existentes.stream().anyMatch(v -> v.getStatus() == StatusVersaoGovernanca.RASCUNHO)) {
            throw new ConflitoException(
                    "Já existe um Rascunho aberto para este Documento.",
                    Map.of("codigo", "RASCUNHO_JA_EXISTENTE"));
        }

        int proximoNumero = existentes.stream().mapToInt(VersaoGovernanca::getNumeroVersao).max().orElse(0) + 1;
        String baseConteudo = existentes.stream()
                .filter(v -> v.getStatus() == StatusVersaoGovernanca.PUBLICADA)
                .findFirst()
                .map(VersaoGovernanca::getConteudo)
                .orElse(null);

        String conteudoInformado = dados == null ? null : normalizar(dados.conteudo());
        String conteudo = conteudoInformado != null ? conteudoInformado : baseConteudo;
        if (conteudo == null) {
            throw new RegraDeNegocioException(
                    "Informe o conteúdo inicial para o Rascunho.",
                    Map.of("codigo", "CONTEUDO_OBRIGATORIO", "erros", Map.of("conteudo", "Conteúdo obrigatório.")));
        }

        OffsetDateTime agora = relogio.agora();
        VersaoGovernanca rascunho = new VersaoGovernanca(doc, proximoNumero, conteudo, ator, agora);
        versoes.saveAndFlush(rascunho);

        String resumo = dados == null ? null : normalizar(dados.resumoAlteracao());
        if (resumo == null) {
            resumo = "Abertura de novo rascunho v" + proximoNumero + ".";
        }
        historicos.saveAndFlush(new HistoricoEdicaoGovernanca(rascunho.getId(), ator, resumo, agora));
        return consultas.buscarVersao(atorId, rascunho.getId());
    }

    public VersaoGovernancaDetalhe atualizarRascunho(Long atorId, Long versaoId,
            AtualizarRascunhoGovernancaRequisicao dados) {
        Usuario ator = buscarAdmin(atorId, "Apenas Capitão ou Gestor pode editar Rascunhos.");
        versoes.travar(versaoId)
                .orElseThrow(() -> new NaoEncontradoException("Versão de governança não encontrada."));
        VersaoGovernanca versao = versoes.buscarCompleta(versaoId)
                .orElseThrow(() -> new NaoEncontradoException("Versão de governança não encontrada."));

        if (versao.getStatus() != StatusVersaoGovernanca.RASCUNHO) {
            throw new ConflitoException(
                    "Versão já publicada é imutável; abra um novo Rascunho para propor alterações.",
                    Map.of("codigo", "VERSAO_PUBLICADA_IMUTAVEL", "statusAtual", versao.getStatus().name()));
        }

        OffsetDateTime agora = relogio.agora();
        versao.atualizarConteudo(dados.conteudo().strip());
        versoes.flush();
        historicos.saveAndFlush(new HistoricoEdicaoGovernanca(
                versao.getId(), ator, dados.resumoAlteracao().strip(), agora));
        return consultas.buscarVersao(atorId, versaoId);
    }

    public VersaoGovernancaDetalhe marcarPronta(Long atorId, Long versaoId) {
        Usuario ator = buscarAdmin(atorId, "Apenas Capitão ou Gestor pode marcar um Rascunho como pronto.");
        versoes.travar(versaoId)
                .orElseThrow(() -> new NaoEncontradoException("Versão de governança não encontrada."));
        VersaoGovernanca versao = versoes.buscarCompleta(versaoId)
                .orElseThrow(() -> new NaoEncontradoException("Versão de governança não encontrada."));

        if (versao.getStatus() != StatusVersaoGovernanca.RASCUNHO) {
            throw new ConflitoException(
                    "Somente Rascunhos podem ser marcados como prontos para publicação.",
                    Map.of("codigo", "VERSAO_PUBLICADA_IMUTAVEL", "statusAtual", versao.getStatus().name()));
        }

        versao.marcarPronta(ator, relogio.agora());
        versoes.flush();
        return consultas.buscarVersao(atorId, versaoId);
    }

    private Usuario buscarAdmin(Long atorId, String mensagem) {
        Usuario ator = equipe.buscarUsuarioCompleto(atorId);
        if (!PoliticaGovernanca.administraGovernanca(ator)) {
            throw new AcessoNegadoException(mensagem);
        }
        return ator;
    }

    private static String normalizar(String s) {
        if (s == null) {
            return null;
        }
        String limpo = s.strip();
        return limpo.isEmpty() ? null : limpo;
    }
}
