package com.procobajaerp.backend.governanca.domain;

import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.equipe.domain.Usuario;

/** Regras de autorização do Módulo 07 (Governança). */
public final class PoliticaGovernanca {

    private PoliticaGovernanca() {
    }

    /** Capitão e Gestor (inclusive Gestor Financeiro) administram rascunhos e acompanham aceites da equipe. */
    public static boolean administraGovernanca(Usuario ator) {
        return ator.isAtivo() && ator.getPerfil().administraEquipe();
    }

    /** Publicação oficial, encerramento e cancelamento de vigência são exclusivos do Capitão. */
    public static boolean ehCapitao(Usuario ator) {
        return ator.isAtivo() && ator.getPerfil() == Perfil.CAPITAO_ADMIN;
    }
}
