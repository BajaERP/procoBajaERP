package com.procobajaerp.backend.documentacao.drive;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

import com.procobajaerp.backend.shared.RegraDeNegocioException;

/** Erro temporário ou de configuração na comunicação com o Google Drive. Responde 503. */
public class DriveIndisponivelException extends ErrorResponseException {

    public DriveIndisponivelException(String mensagem) {
        this(mensagem, Map.of());
    }

    public DriveIndisponivelException(String mensagem, Map<String, ?> propriedades) {
        super(HttpStatus.SERVICE_UNAVAILABLE,
                RegraDeNegocioException.problema(HttpStatus.SERVICE_UNAVAILABLE, mensagem, propriedades), null);
    }

    @Override
    public String getMessage() {
        return getBody().getDetail();
    }
}
