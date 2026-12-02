package com.procobajaerp.backend.documentacao.drive;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

import com.procobajaerp.backend.shared.RegraDeNegocioException;

/** Versão histórica registrada no ERP que não pode mais ser baixada no Drive. Responde 410. */
public class VersaoIndisponivelNoDriveException extends ErrorResponseException {

    public VersaoIndisponivelNoDriveException() {
        super(HttpStatus.GONE,
                RegraDeNegocioException.problema(HttpStatus.GONE, "Versão indisponível no Drive",
                        Map.of("versaoIndisponivel", true)),
                null);
    }

    @Override
    public String getMessage() {
        return getBody().getDetail();
    }
}
