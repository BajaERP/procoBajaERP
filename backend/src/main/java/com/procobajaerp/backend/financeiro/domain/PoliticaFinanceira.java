package com.procobajaerp.backend.financeiro.domain;

import java.util.Collection;

import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.equipe.domain.Subsistema;
import com.procobajaerp.backend.equipe.domain.Usuario;

/** Regras de autorização, escopo e confidencialidade (RF32) para Gestão Financeira. */
public final class PoliticaFinanceira {

    private PoliticaFinanceira() {
    }

    public static boolean isFinanceiro(Usuario ator) {
        return ator.isAtivo() && (ator.getPerfil() == Perfil.CAPITAO_ADMIN || ator.isGestorFinanceiro());
    }

    public static PapelAprovador papelAprovadorDe(Usuario ator) {
        if (!ator.isAtivo()) {
            return null;
        }
        if (ator.getPerfil() == Perfil.CAPITAO_ADMIN) {
            return PapelAprovador.CAPITAO;
        }
        if (ator.isGestorFinanceiro()) {
            return PapelAprovador.GESTOR_FINANCEIRO;
        }
        return null;
    }

    public static boolean podeSolicitarCompra(Usuario ator) {
        if (!ator.isAtivo()) {
            return false;
        }
        return switch (ator.getPerfil()) {
            case CAPITAO_ADMIN, GESTOR -> true;
            case LIDER, MEMBRO -> ator.getSubsistema() != null && ator.getSubsistema().isAtivo();
            case ORIENTADOR -> false;
        };
    }

    public static boolean podeSolicitarEscopoGeralECompartilhado(Usuario ator) {
        return ator.isAtivo() && ator.getPerfil().administraEquipe();
    }

    public static boolean podeVerSolicitacao(Usuario ator, SolicitacaoCompra solicitacao,
            Collection<Subsistema> subsistemasRevisaoAtual) {
        return switch (ator.getPerfil()) {
            case CAPITAO_ADMIN, GESTOR -> true;
            case ORIENTADOR -> solicitacao.getEscopo() == EscopoCompra.GERAL
                    || subsistemasRevisaoAtual.stream().anyMatch(Subsistema::isAtivo);
            case LIDER, MEMBRO -> solicitacao.getSolicitante().getId().equals(ator.getId())
                    || (ator.getSubsistema() != null && subsistemasRevisaoAtual.stream()
                            .anyMatch(s -> s.getId().equals(ator.getSubsistema().getId())));
        };
    }

    public static boolean valoresAutorizados(Usuario ator, SolicitacaoCompra solicitacao) {
        if (isFinanceiro(ator)) {
            return true;
        }
        return solicitacao.getSolicitante().getId().equals(ator.getId()) && !solicitacao.getStatus().encerrada();
    }

    public static boolean podeEditarOuGerenciarOrcamentos(Usuario ator, SolicitacaoCompra solicitacao) {
        return solicitacao.getStatus() == StatusCompra.PLANEJADA
                && (isFinanceiro(ator) || solicitacao.getSolicitante().getId().equals(ator.getId()));
    }

    public static boolean podeRetirarDaAnalise(Usuario ator, SolicitacaoCompra solicitacao) {
        return solicitacao.getStatus() == StatusCompra.AGUARDANDO_APROVACAO
                && (isFinanceiro(ator) || solicitacao.getSolicitante().getId().equals(ator.getId()));
    }

    public static boolean podePrepararNovaRevisao(Usuario ator, SolicitacaoCompra solicitacao, boolean compraJaPaga) {
        if (solicitacao.getStatus() == StatusCompra.REPROVADA) {
            return isFinanceiro(ator) || solicitacao.getSolicitante().getId().equals(ator.getId());
        }
        if (solicitacao.getStatus() == StatusCompra.APROVADA && !compraJaPaga) {
            return isFinanceiro(ator);
        }
        return false;
    }

    public static boolean podeCancelarSolicitacao(Usuario ator, SolicitacaoCompra solicitacao) {
        return switch (solicitacao.getStatus()) {
            case PLANEJADA, AGUARDANDO_APROVACAO, REPROVADA ->
                isFinanceiro(ator) || solicitacao.getSolicitante().getId().equals(ator.getId());
            case APROVADA, REALIZADA_PAGA, CANCELADA -> false;
        };
    }

    public static boolean podeVerFornecedores(Usuario ator) {
        return isFinanceiro(ator) || podeSolicitarCompra(ator);
    }

    public static boolean podeGerenciarFornecedores(Usuario ator) {
        return isFinanceiro(ator);
    }
}
