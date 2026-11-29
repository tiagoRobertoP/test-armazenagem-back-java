package br.com.armazenagem.exception;

import org.springframework.http.HttpStatus;

/**
 * Base das recusas por regra de negócio. Carrega o status HTTP e o código que
 * vão para a resposta; a mensagem é o texto exibido ao usuário.
 */
public class RegraDeNegocioException extends RuntimeException {

    private final HttpStatus status;
    private final CodigoErro codigo;

    public RegraDeNegocioException(HttpStatus status, CodigoErro codigo, String mensagem) {
        super(mensagem);
        this.status = status;
        this.codigo = codigo;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public CodigoErro getCodigo() {
        return codigo;
    }
}
