package br.com.armazenagem.controller;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.http.MediaType;

import br.com.armazenagem.dto.ErroResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

/**
 * Anotações que descrevem, na documentação OpenAPI, as respostas de erro de
 * cada endpoint. Não mudam o comportamento da API.
 */
public final class RespostasDeErro {

    private RespostasDeErro() {
    }

    /** 400: campos inválidos ou recusa por regra de armazenamento. */
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @ApiResponse(responseCode = "400", description = "Requisição inválida ou recusada por regra de negócio",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ErroResponse.class)))
    public @interface Requisicao {
    }

    /** 404: o recurso informado não existe. */
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @ApiResponse(responseCode = "404", description = "Ingrediente ou compartimento não encontrado",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ErroResponse.class)))
    public @interface NaoEncontrado {
    }

    /** 409: nome duplicado ou ingrediente que já tem movimentações. */
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @ApiResponse(responseCode = "409", description = "Conflito: `INGREDIENTE_DUPLICADO` ou `INGREDIENTE_EM_USO`",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ErroResponse.class)))
    public @interface Conflito {
    }
}
