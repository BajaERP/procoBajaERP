package com.procobajaerp.backend.pessoas.domain;

import com.procobajaerp.backend.equipe.domain.Perfil;
import com.procobajaerp.backend.equipe.domain.Subsistema;
import com.procobajaerp.backend.equipe.domain.Usuario;

/** Regras de autorização e escopo do Módulo 04 (Pessoas e Participação). */
public final class PoliticaPessoas {

    private PoliticaPessoas() {
    }

    public static boolean administraPessoas(Usuario ator) {
        return ator.isAtivo() && ator.getPerfil().administraEquipe();
    }

    public static boolean podeRegistrarChamada(Usuario ator) {
        if (!ator.isAtivo()) {
            return false;
        }
        if (ator.getPerfil().administraEquipe()) {
            return true;
        }
        return ator.getPerfil() == Perfil.LIDER
                && ator.getSubsistema() != null
                && ator.getSubsistema().isAtivo();
    }

    public static boolean podeEditarPresencaAntesValidacao(Usuario ator, RegistroPresenca registro) {
        if (registro.isValidado() || !ator.isAtivo()) {
            return false;
        }
        if (administraPessoas(ator)) {
            return true;
        }
        return ator.getPerfil() == Perfil.LIDER
                && ator.getSubsistema() != null
                && ator.getSubsistema().isAtivo()
                && registro.getSubsistema() != null
                && registro.getSubsistema().getId().equals(ator.getSubsistema().getId());
    }

    public static boolean podeVerPresencaIndividual(Usuario ator, RegistroPresenca registro) {
        if (!ator.isAtivo() || ator.getPerfil() == Perfil.ORIENTADOR) {
            return false;
        }
        if (administraPessoas(ator) || registro.getUsuario().getId().equals(ator.getId())) {
            return true;
        }
        return ator.getPerfil() == Perfil.LIDER
                && ator.getSubsistema() != null
                && registro.getSubsistema() != null
                && registro.getSubsistema().getId().equals(ator.getSubsistema().getId());
    }

    public static boolean pertenceAoSubsistema(Usuario ator, Subsistema subsistema) {
        return ator.isAtivo()
                && ator.getPerfil() == Perfil.LIDER
                && ator.getSubsistema() != null
                && ator.getSubsistema().isAtivo()
                && subsistema != null
                && ator.getSubsistema().getId().equals(subsistema.getId());
    }
}
