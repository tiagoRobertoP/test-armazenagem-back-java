package br.com.armazenagem.exception;

import org.springframework.http.HttpStatus;

public class NaoEncontradoException extends RegraDeNegocioException {

    public NaoEncontradoException(String mensagem) {
        super(HttpStatus.NOT_FOUND, CodigoErro.NAO_ENCONTRADO, mensagem);
    }
}
