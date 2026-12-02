package com.procobajaerp.backend.documentacao.domain;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.equipe.domain.Usuario;

/**
 * Matriz de autorização contextual da biblioteca de Documentação.
 * {@link Perfil#GESTOR} só acessa {@code FINANCEIRO_CONFIDENCIAL} quando {@link Usuario#isGestorFinanceiro()} é verdadeiro.
 */
public final class PoliticaDocumentos {

    private PoliticaDocumentos() {
    }

    public static boolean podeConsultar(Usuario usuario, Documento documento) {
        if (!usuario.isAtivo()) {
            return false;
        }
        if (!documento.isAtivo() && !ehGestaoSuperior(usuario)) {
            return false;
        }
        return switch (documento.getConfidencialidade()) {
            case COMUM -> !documento.isRestritoASubsistemas()
                    || ehGestaoSuperior(usuario)
                    || (usuario.getPerfil() != Perfil.ORIENTADOR
                            && usuario.getSubsistema() != null
                            && documento.autorizaSubsistema(usuario.getSubsistema().getId()));
            case ADMIN_CONFIDENCIAL -> ehGestaoSuperior(usuario);
            case FINANCEIRO_CONFIDENCIAL -> usuario.getPerfil() == Perfil.CAPITAO_ADMIN
                    || usuario.isGestorFinanceiro();
        };
    }

    public static boolean ehGestaoSuperior(Usuario usuario) {
        return usuario.getPerfil() == Perfil.CAPITAO_ADMIN || usuario.getPerfil() == Perfil.GESTOR;
    }

    public static boolean podeGerenciarFinanceiroConfidencial(Usuario usuario) {
        return usuario.getPerfil() == Perfil.CAPITAO_ADMIN || usuario.isGestorFinanceiro();
    }

    public static boolean podeGerenciarMetadados(Usuario usuario, Documento documento) {
        return documento.isAtivo() && ehGestaoSuperior(usuario) && podeConsultar(usuario, documento);
    }

    public static boolean podeReclassificar(
            Usuario usuario,
            Documento documento,
            ConfidencialidadeDocumento novaConfidencialidade) {
        if (!podeGerenciarMetadados(usuario, documento)) {
            return false;
        }
        boolean envolveFinanceiro = documento.getConfidencialidade() == ConfidencialidadeDocumento.FINANCEIRO_CONFIDENCIAL
                || novaConfidencialidade == ConfidencialidadeDocumento.FINANCEIRO_CONFIDENCIAL;
        return !envolveFinanceiro || podeGerenciarFinanceiroConfidencial(usuario);
    }

    public static boolean ehAmpliacaoDeAcesso(
            ConfidencialidadeDocumento atual,
            boolean atualRestrito,
            Collection<Long> atuaisAutorizados,
            ConfidencialidadeDocumento novo,
            boolean novoRestrito,
            Collection<Long> novosAutorizados) {
        if (atual == ConfidencialidadeDocumento.FINANCEIRO_CONFIDENCIAL
                && novo != ConfidencialidadeDocumento.FINANCEIRO_CONFIDENCIAL) {
            return true;
        }
        if (atual == ConfidencialidadeDocumento.ADMIN_CONFIDENCIAL && novo == ConfidencialidadeDocumento.COMUM) {
            return true;
        }
        if (atual == ConfidencialidadeDocumento.COMUM && novo == ConfidencialidadeDocumento.COMUM) {
            if (atualRestrito && !novoRestrito) {
                return true;
            }
            if (atualRestrito && novoRestrito) {
                Set<Long> anteriores = Set.copyOf(atuaisAutorizados);
                return novosAutorizados.stream().anyMatch(id -> !anteriores.contains(id));
            }
        }
        return false;
    }

    public static boolean podeEnviarNaClassificacao(
            Usuario usuario,
            ConfidencialidadeDocumento confidencialidade,
            boolean restritoASubsistemas,
            Collection<Long> subsistemasAutorizadosIds) {
        if (!usuario.isAtivo()) {
            return false;
        }
        return switch (confidencialidade) {
            case COMUM -> {
                if (!restritoASubsistemas) {
                    yield true;
                }
                if (ehGestaoSuperior(usuario)) {
                    yield true;
                }
                yield usuario.getPerfil() != Perfil.ORIENTADOR
                        && usuario.getSubsistema() != null
                        && subsistemasAutorizadosIds != null
                        && subsistemasAutorizadosIds.contains(usuario.getSubsistema().getId());
            }
            case ADMIN_CONFIDENCIAL -> ehGestaoSuperior(usuario);
            case FINANCEIRO_CONFIDENCIAL -> podeGerenciarFinanceiroConfidencial(usuario);
        };
    }

    public static boolean podePublicarVersao(Usuario usuario, Documento documento) {
        if (!documento.isAtivo() || !podeConsultar(usuario, documento)) {
            return false;
        }
        if (ehGestaoSuperior(usuario)) {
            return true;
        }
        return documento.getEnviadoPor() != null && documento.getEnviadoPor().getId().equals(usuario.getId());
    }

    public static boolean podeSolicitarExclusao(Usuario usuario, Documento documento) {
        if (!documento.isAtivo() || !podeConsultar(usuario, documento)) {
            return false;
        }
        if (ehGestaoSuperior(usuario)) {
            return true;
        }
        if (usuario.getPerfil() != Perfil.LIDER
                || usuario.getSubsistema() == null
                || !usuario.getSubsistema().isAtivo()) {
            return false;
        }
        Long subId = usuario.getSubsistema().getId();
        boolean temContextoSubsistema = !documento.getSubsistemasAssociados().isEmpty()
                || !documento.getSubsistemasAutorizados().isEmpty();
        if (!temContextoSubsistema) {
            return documento.getEnviadoPor() != null && documento.getEnviadoPor().getId().equals(usuario.getId());
        }
        return documento.associaSubsistema(subId) || documento.autorizaSubsistema(subId);
    }

    public static boolean podeDecidirExclusao(Usuario usuario, Documento documento) {
        if (!ehGestaoSuperior(usuario)) {
            return false;
        }
        if (documento.getConfidencialidade() == ConfidencialidadeDocumento.FINANCEIRO_CONFIDENCIAL) {
            return podeGerenciarFinanceiroConfidencial(usuario);
        }
        return true;
    }

    public static boolean podeRestaurar(Usuario usuario, Documento documento) {
        return !documento.isAtivo()
                && documento.getEnviadoALixeiraEm() != null
                && podeDecidirExclusao(usuario, documento);
    }

    public static List<ConfidencialidadeDocumento> classificacoesVisiveisParaEnvio(Usuario usuario) {
        if (podeGerenciarFinanceiroConfidencial(usuario)) {
            return List.of(
                    ConfidencialidadeDocumento.COMUM,
                    ConfidencialidadeDocumento.ADMIN_CONFIDENCIAL,
                    ConfidencialidadeDocumento.FINANCEIRO_CONFIDENCIAL);
        }
        if (ehGestaoSuperior(usuario)) {
            return List.of(ConfidencialidadeDocumento.COMUM, ConfidencialidadeDocumento.ADMIN_CONFIDENCIAL);
        }
        return List.of(ConfidencialidadeDocumento.COMUM);
    }

    public static Set<Long> idsSubsistemas(Collection<com.procobajaerp.backend.equipe.domain.Subsistema> lista) {
        return lista.stream().map(com.procobajaerp.backend.equipe.domain.Subsistema::getId).collect(Collectors.toSet());
    }
}
