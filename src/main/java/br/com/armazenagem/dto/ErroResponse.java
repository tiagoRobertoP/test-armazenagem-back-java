package br.com.armazenagem.dto;

import java.util.List;

import br.com.armazenagem.exception.CampoInvalido;
import br.com.armazenagem.exception.CodigoErro;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Formato das respostas de erro, usado só para descrevê-las na documentação
 * OpenAPI. As respostas em si são montadas como {@code ProblemDetail} pelo
 * {@code TratadorDeErros}.
 */
@Schema(name = "Erro", description = "Resposta de erro no formato ProblemDetail (RFC 9457), com o campo extra `codigo`")
public record ErroResponse(

        @Schema(example = "Bad Request")
        String title,

        @Schema(example = "400")
        int status,

        @Schema(description = "Mensagem para exibir ao usuário",
                example = "O compartimento C1 comporta 600 kg de ingredientes secos e tem 350 kg livres; "
                        + "a entrada de 400 kg não cabe.")
        String detail,

        @Schema(description = "Caminho da requisição", example = "/api/v1/movimentacoes")
        String instance,

        @Schema(description = "Identifica o caso de erro para o cliente")
        CodigoErro codigo,

        @Schema(description = "Presente apenas em `DADOS_INVALIDOS` por validação de campos")
        List<CampoInvalido> campos) {
}
