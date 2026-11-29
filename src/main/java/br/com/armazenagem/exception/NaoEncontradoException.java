package br.com.armazenagem.exception;

import org.springframework.http.HttpStatus;

public class NaoEncontradoException extends RegraDeNegocioException {

    public NaoEncontradoException(String mensagem) {
        super(HttpStatus.NOT_FOUND, CodigoErro.NAO_ENCONTRADO, mensagem);
    }

    public static NaoEncontradoException ingrediente(Long id) {
        return new NaoEncontradoException("Ingrediente %d não encontrado.".formatted(id));
    }

    public static NaoEncontradoException compartimento(String codigo) {
        return new NaoEncontradoException(
                "Compartimento '%s' não encontrado. Os compartimentos são C1, C2, C3, C4 e C5.".formatted(codigo));
    }
}
