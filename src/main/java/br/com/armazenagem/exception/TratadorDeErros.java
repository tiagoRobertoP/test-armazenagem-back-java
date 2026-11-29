package br.com.armazenagem.exception;

import java.net.URI;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import tools.jackson.core.exc.StreamReadException;
import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.databind.exc.MismatchedInputException;

/**
 * Converte exceções em respostas {@link ProblemDetail} com o campo extra
 * {@code codigo}. Os erros padrão do Spring MVC (método não permitido, tipo de
 * mídia etc.) continuam tratados pela classe base e também recebem o código.
 */
@RestControllerAdvice
public class TratadorDeErros extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(TratadorDeErros.class);

    private static final String CODIGO = "codigo";
    private static final String CAMPOS = "campos";

    @ExceptionHandler(RegraDeNegocioException.class)
    public ResponseEntity<Object> regraDeNegocio(RegraDeNegocioException ex, WebRequest request) {
        // Uma linha por recusa. "Não encontrado" é rotina e fica fora do nível de aviso.
        if (ex.getCodigo() == CodigoErro.NAO_ENCONTRADO) {
            log.debug("Não encontrado: {}", ex.getMessage());
        } else {
            log.warn("Recusa {}: {}", ex.getCodigo(), ex.getMessage());
        }
        ProblemDetail problema = problema(ex.getStatus(), ex.getCodigo(), ex.getMessage());
        return handleExceptionInternal(ex, problema, new HttpHeaders(), ex.getStatus(), request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> erroInesperado(Exception ex, WebRequest request) {
        log.error("Erro inesperado ao processar a requisição", ex);
        HttpStatus status = HttpStatus.INTERNAL_SERVER_ERROR;
        ProblemDetail problema = problema(status, CodigoErro.ERRO_INTERNO,
                "Ocorreu um erro inesperado. Tente novamente.");
        return handleExceptionInternal(ex, problema, new HttpHeaders(), status, request);
    }

    /** Campos que falharam na validação do corpo ({@code @Valid}). */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {

        List<CampoInvalido> campos = ex.getBindingResult().getFieldErrors().stream()
                .map(erro -> new CampoInvalido(erro.getField(), erro.getDefaultMessage()))
                .toList();

        ProblemDetail problema = problema(HttpStatus.BAD_REQUEST, CodigoErro.DADOS_INVALIDOS,
                "Um ou mais campos são inválidos.");
        problema.setProperty(CAMPOS, campos);
        return handleExceptionInternal(ex, problema, headers, HttpStatus.BAD_REQUEST, request);
    }

    /** Corpo ausente, JSON malformado ou valor que não cabe no tipo do campo. */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {

        ProblemDetail problema = problema(HttpStatus.BAD_REQUEST, CodigoErro.DADOS_INVALIDOS,
                mensagemDeCorpoIlegivel(ex.getCause()));
        return handleExceptionInternal(ex, problema, headers, HttpStatus.BAD_REQUEST, request);
    }

    /** Parâmetro de caminho ou de consulta com valor inválido (id não numérico, enum inexistente). */
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(
            TypeMismatchException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {

        String nome = ex instanceof MethodArgumentTypeMismatchException doArgumento
                ? doArgumento.getName()
                : ex.getPropertyName();
        String mensagem = "O valor '%s' é inválido para o parâmetro '%s'.".formatted(ex.getValue(), nome)
                + valoresAceitos(ex.getRequiredType());

        ProblemDetail problema = problema(HttpStatus.BAD_REQUEST, CodigoErro.DADOS_INVALIDOS, mensagem);
        return handleExceptionInternal(ex, problema, headers, HttpStatus.BAD_REQUEST, request);
    }

    /** Caminho que não corresponde a nenhum endpoint. */
    @Override
    protected ResponseEntity<Object> handleNoResourceFoundException(
            NoResourceFoundException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {

        ProblemDetail problema = problema(HttpStatus.NOT_FOUND, CodigoErro.NAO_ENCONTRADO,
                "Recurso não encontrado.");
        return handleExceptionInternal(ex, problema, headers, HttpStatus.NOT_FOUND, request);
    }

    /** Verbo HTTP que o endpoint não aceita. O cabeçalho {@code Allow} vem em {@code headers}. */
    @Override
    protected ResponseEntity<Object> handleHttpRequestMethodNotSupported(
            HttpRequestMethodNotSupportedException ex, HttpHeaders headers, HttpStatusCode status,
            WebRequest request) {

        ProblemDetail problema = problema(HttpStatus.METHOD_NOT_ALLOWED, CodigoErro.REQUISICAO_INVALIDA,
                "O método %s não é permitido para este recurso.".formatted(ex.getMethod()));
        return handleExceptionInternal(ex, problema, headers, HttpStatus.METHOD_NOT_ALLOWED, request);
    }

    /**
     * Ponto comum a todas as respostas de erro: preenche {@code instance} com o
     * caminho da requisição e garante o campo {@code codigo} também nas
     * respostas montadas pela classe base.
     */
    @Override
    protected ResponseEntity<Object> createResponseEntity(
            Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {

        if (body instanceof ProblemDetail problema) {
            if (problema.getInstance() == null && request instanceof ServletWebRequest servlet) {
                problema.setInstance(URI.create(servlet.getRequest().getRequestURI()));
            }
            if (problema.getProperties() == null || !problema.getProperties().containsKey(CODIGO)) {
                problema.setProperty(CODIGO, codigoPadrao(statusCode));
            }
        }
        return super.createResponseEntity(body, headers, statusCode, request);
    }

    private static ProblemDetail problema(HttpStatus status, CodigoErro codigo, String mensagem) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, mensagem);
        problema.setProperty(CODIGO, codigo);
        return problema;
    }

    private static CodigoErro codigoPadrao(HttpStatusCode status) {
        if (status.value() == HttpStatus.BAD_REQUEST.value()) {
            return CodigoErro.DADOS_INVALIDOS;
        }
        if (status.value() == HttpStatus.NOT_FOUND.value()) {
            return CodigoErro.NAO_ENCONTRADO;
        }
        return status.is5xxServerError() ? CodigoErro.ERRO_INTERNO : CodigoErro.REQUISICAO_INVALIDA;
    }

    private static String mensagemDeCorpoIlegivel(Throwable causa) {
        if (causa instanceof InvalidFormatException formato) {
            return "O valor '%s' é inválido para o campo '%s'.".formatted(formato.getValue(), campo(formato))
                    + valoresAceitos(formato.getTargetType());
        }
        if (causa instanceof MismatchedInputException incompativel && !incompativel.getPath().isEmpty()) {
            return "O valor informado para o campo '%s' é inválido.".formatted(campo(incompativel));
        }
        if (causa instanceof StreamReadException) {
            return "O corpo da requisição não é um JSON válido.";
        }
        return "O corpo da requisição é obrigatório e deve ser um JSON válido.";
    }

    private static String campo(MismatchedInputException ex) {
        return ex.getPath().stream()
                .map(referencia -> referencia.getPropertyName() != null
                        ? referencia.getPropertyName()
                        : "[" + referencia.getIndex() + "]")
                .collect(Collectors.joining("."));
    }

    /** Completa a mensagem com o que é aceito: os valores de um enum ou o formato de uma data. */
    private static String valoresAceitos(Class<?> tipo) {
        if (tipo == LocalDate.class) {
            return " Use o formato AAAA-MM-DD.";
        }
        if (tipo == null || !tipo.isEnum()) {
            return "";
        }
        String valores = Arrays.stream(tipo.getEnumConstants())
                .map(Object::toString)
                .collect(Collectors.joining(", "));
        return " Valores aceitos: " + valores + ".";
    }
}
