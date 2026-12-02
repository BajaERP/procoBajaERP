package com.procobajaerp.backend.governanca.service;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.procobajaerp.backend.auditoria.service.AuditoriaService;
import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.equipe.domain.Usuario;
import com.procobajaerp.backend.equipe.service.CatalogoEquipeService;
import com.procobajaerp.backend.governanca.domain.AceiteGovernanca;
import com.procobajaerp.backend.governanca.domain.DocumentoGovernanca;
import com.procobajaerp.backend.governanca.domain.HistoricoEdicaoGovernanca;
import com.procobajaerp.backend.governanca.domain.PoliticaGovernanca;
import com.procobajaerp.backend.governanca.domain.SituacaoVigencia;
import com.procobajaerp.backend.governanca.domain.StatusVersaoGovernanca;
import com.procobajaerp.backend.governanca.domain.VersaoGovernanca;
import com.procobajaerp.backend.governanca.dto.AtualizarRascunhoGovernancaRequisicao;
import com.procobajaerp.backend.governanca.dto.CriarDocumentoGovernancaRequisicao;
import com.procobajaerp.backend.governanca.dto.CriarRascunhoGovernancaRequisicao;
import com.procobajaerp.backend.governanca.dto.DocumentoGovernancaDetalhe;
import com.procobajaerp.backend.governanca.dto.MotivoGovernancaRequisicao;
import com.procobajaerp.backend.governanca.dto.PublicarVersaoRequisicao;
import com.procobajaerp.backend.governanca.dto.VersaoGovernancaDetalhe;
import com.procobajaerp.backend.governanca.repository.AceiteGovernancaRepository;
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

    private static final String ENTIDADE_AUDITORIA = "VERSAO_GOVERNANCA";

    private final DocumentoGovernancaRepository documentos;
    private final VersaoGovernancaRepository versoes;
    private final HistoricoEdicaoGovernancaRepository historicos;
    private final AceiteGovernancaRepository aceites;
    private final AuditoriaService auditoria;
    private final CatalogoEquipeService equipe;
    private final RelogioGovernanca relogio;
    private final GovernancaConsultaService consultas;

    public GovernancaEscritaService(DocumentoGovernancaRepository documentos,
            VersaoGovernancaRepository versoes,
            HistoricoEdicaoGovernancaRepository historicos,
            AceiteGovernancaRepository aceites,
            AuditoriaService auditoria,
            CatalogoEquipeService equipe,
            RelogioGovernanca relogio,
            GovernancaConsultaService consultas) {
        this.documentos = documentos;
        this.versoes = versoes;
        this.historicos = historicos;
        this.aceites = aceites;
        this.auditoria = auditoria;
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

    public VersaoGovernancaDetalhe publicar(Long atorId, Long versaoId, PublicarVersaoRequisicao dados) {
        Usuario capitao = equipe.buscarUsuarioCompleto(atorId);
        if (!PoliticaGovernanca.ehCapitao(capitao)) {
            throw new AcessoNegadoException("Apenas o Capitão pode publicar Versões oficiais de Governança.");
        }

        VersaoGovernanca alvoAlvoLock = versoes.travar(versaoId)
                .orElseThrow(() -> new NaoEncontradoException("Versão de governança não encontrada."));
        documentos.travar(alvoAlvoLock.getDocumento().getId());

        VersaoGovernanca versao = versoes.buscarCompleta(versaoId)
                .orElseThrow(() -> new NaoEncontradoException("Versão de governança não encontrada."));

        if (versao.getStatus() != StatusVersaoGovernanca.RASCUNHO) {
            throw new ConflitoException(
                    "Esta Versão já foi publicada.",
                    Map.of("codigo", "VERSAO_JA_PUBLICADA", "statusAtual", versao.getStatus().name()));
        }

        List<HistoricoEdicaoGovernanca> hist = historicos.listarDaVersao(versaoId);
        String esperada = dados == null ? null : normalizar(dados.revisaoEsperada());
        String hashAtual = GovernancaConsultaService.calcularRevisaoHash(versao, hist);
        if (esperada != null && !esperada.equals(hashAtual)) {
            throw new ConflitoException(
                    "O Rascunho foi alterado após a revisão carregada na tela. Atualize antes de publicar.",
                    Map.of("codigo", "RASCUNHO_DESATUALIZADO", "statusAtual", StatusVersaoGovernanca.RASCUNHO.name()));
        }

        boolean preparadoApenasPeloCapitao = versao.getCriadaPor().getPerfil() == Perfil.CAPITAO_ADMIN
                && hist.stream().allMatch(h -> h.getEditadoPor().getPerfil() == Perfil.CAPITAO_ADMIN);
        if (!preparadoApenasPeloCapitao && versao.getProntaEm() == null) {
            throw new ConflitoException(
                    "Rascunho preparado ou editado por Gestor precisa estar marcado como Pronto para publicação.",
                    Map.of("codigo", "RASCUNHO_NAO_PRONTO", "statusAtual", StatusVersaoGovernanca.RASCUNHO.name()));
        }

        OffsetDateTime agora = relogio.agora();
        OffsetDateTime inicio = (dados != null && dados.vigenciaInicio() != null) ? dados.vigenciaInicio() : agora;
        if (inicio.toInstant().isBefore(agora.toInstant())) {
            throw new RegraDeNegocioException(
                    "A data de início de Vigência não pode estar no passado.",
                    Map.of("codigo", "VIGENCIA_NO_PASSADO", "erros", Map.of("vigenciaInicio", "Data no passado.")));
        }

        List<VersaoGovernanca> doDocumento = versoes.listarDoDocumento(versao.getDocumento().getId());
        VersaoGovernanca futuraExistente = doDocumento.stream()
                .filter(v -> v.situacaoEm(agora) == SituacaoVigencia.FUTURA)
                .findFirst()
                .orElse(null);

        if (inicio.toInstant().isAfter(agora.toInstant()) && futuraExistente != null) {
            throw new ConflitoException(
                    "Este Documento já possui uma Versão publicada com vigência futura.",
                    Map.of("codigo", "VERSAO_FUTURA_JA_EXISTENTE"));
        }

        VersaoGovernanca vigenteAtual = doDocumento.stream()
                .filter(v -> v.situacaoEm(agora) == SituacaoVigencia.VIGENTE)
                .findFirst()
                .orElse(null);

        if (vigenteAtual != null) {
            vigenteAtual.encerrarPorSubstituicao(inicio);
            versoes.flush();
        }

        versao.publicar(capitao, agora, inicio);
        if (futuraExistente != null && !inicio.toInstant().isAfter(agora.toInstant())) {
            versao.encerrarPorSubstituicao(futuraExistente.getVigenciaInicio());
        }
        versoes.flush();

        // Atribui pendência inicial de Aceite para todos os Usuários ativos na publicação (inclusive o Capitão).
        List<Usuario> ativos = equipe.listarUsuariosCompletos().stream()
                .filter(Usuario::isAtivo)
                .toList();
        for (Usuario u : ativos) {
            aceites.save(new AceiteGovernanca(versao, u, agora));
        }
        aceites.flush();

        auditoria.registrar(
                capitao.getId(),
                ENTIDADE_AUDITORIA,
                versao.getId(),
                "PUBLICADA",
                AuditoriaService.detalhes(
                        "documentoId", versao.getDocumento().getId(),
                        "numeroVersao", versao.getNumeroVersao(),
                        "vigenciaInicio", inicio.toString(),
                        "usuariosAtribuidos", ativos.size()));

        return consultas.buscarVersao(atorId, versaoId);
    }

    public VersaoGovernancaDetalhe encerrar(Long atorId, Long versaoId, MotivoGovernancaRequisicao dados) {
        Usuario capitao = equipe.buscarUsuarioCompleto(atorId);
        if (!PoliticaGovernanca.ehCapitao(capitao)) {
            throw new AcessoNegadoException("Apenas o Capitão pode encerrar uma Vigência de Governança.");
        }

        VersaoGovernanca travada = versoes.travar(versaoId)
                .orElseThrow(() -> new NaoEncontradoException("Versão de governança não encontrada."));
        documentos.travar(travada.getDocumento().getId());

        VersaoGovernanca versao = versoes.buscarCompleta(versaoId)
                .orElseThrow(() -> new NaoEncontradoException("Versão de governança não encontrada."));
        OffsetDateTime agora = relogio.agora();
        SituacaoVigencia situacao = versao.situacaoEm(agora);
        if (situacao != SituacaoVigencia.VIGENTE) {
            throw new ConflitoException(
                    "Somente uma Versão atualmente vigente pode ser encerrada sem substituta.",
                    Map.of("codigo", "ESTADO_INCOMPATIVEL", "statusAtual", situacao.name()));
        }

        OffsetDateTime fim = agora.toInstant().isAfter(versao.getVigenciaInicio().toInstant())
                ? agora
                : versao.getVigenciaInicio().plusNanos(1_000_000L);
        String motivo = dados.motivo().strip();
        versao.encerrarSemSubstituta(capitao, fim, motivo);
        versoes.flush();

        auditoria.registrar(
                capitao.getId(),
                ENTIDADE_AUDITORIA,
                versao.getId(),
                "VIGENCIA_ENCERRADA",
                AuditoriaService.detalhes("motivo", motivo, "vigenciaFim", fim.toString()));
        return consultas.buscarVersao(atorId, versaoId);
    }

    public VersaoGovernancaDetalhe cancelar(Long atorId, Long versaoId, MotivoGovernancaRequisicao dados) {
        Usuario capitao = equipe.buscarUsuarioCompleto(atorId);
        if (!PoliticaGovernanca.ehCapitao(capitao)) {
            throw new AcessoNegadoException("Apenas o Capitão pode cancelar uma Versão futura de Governança.");
        }

        VersaoGovernanca travada = versoes.travar(versaoId)
                .orElseThrow(() -> new NaoEncontradoException("Versão de governança não encontrada."));
        documentos.travar(travada.getDocumento().getId());

        VersaoGovernanca versao = versoes.buscarCompleta(versaoId)
                .orElseThrow(() -> new NaoEncontradoException("Versão de governança não encontrada."));
        OffsetDateTime agora = relogio.agora();
        SituacaoVigencia situacao = versao.situacaoEm(agora);
        if (situacao != SituacaoVigencia.FUTURA) {
            throw new ConflitoException(
                    "O cancelamento só é permitido antes da entrada em vigor de uma Versão futura.",
                    Map.of("codigo", "ESTADO_INCOMPATIVEL", "statusAtual", situacao.name()));
        }

        String motivo = dados.motivo().strip();
        OffsetDateTime inicioFuturo = versao.getVigenciaInicio();
        versao.cancelarEntradaEmVigor(capitao, motivo);
        versoes.flush();

        // Restaura a Versão anteriormente vigente quando havia encerramento programado exatamente em inicioFuturo.
        VersaoGovernanca anterior = versoes.listarDoDocumento(versao.getDocumento().getId()).stream()
                .filter(v -> !v.getId().equals(versao.getId()))
                .filter(v -> v.getFimPor() == null
                        && v.getVigenciaFim() != null
                        && v.getVigenciaFim().toInstant().equals(inicioFuturo.toInstant()))
                .findFirst()
                .orElse(null);
        if (anterior != null) {
            anterior.restaurarVigenciaIndeterminada();
            versoes.flush();
        }

        auditoria.registrar(
                capitao.getId(),
                ENTIDADE_AUDITORIA,
                versao.getId(),
                "VIGENCIA_FUTURA_CANCELADA",
                AuditoriaService.detalhes(
                        "motivo", motivo,
                        "versaoAnteriorRestauradaId", anterior == null ? null : anterior.getId()));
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
