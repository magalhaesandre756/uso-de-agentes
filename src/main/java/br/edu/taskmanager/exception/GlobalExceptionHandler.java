package br.edu.taskmanager.exception;

import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Converte toda exceção em {@link ApiError}, para que a API tenha um único formato de erro
 * e nunca exponha stack traces ou mensagens internas ao frontend.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String INVALID_DATA = "Dados inválidos";

    @ExceptionHandler(TaskNotFoundException.class)
    ResponseEntity<ApiError> notFound(TaskNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), Map.of());
    }

    /** Regra de negócio do Service (ex.: título só com espaços). */
    @ExceptionHandler(InvalidTaskException.class)
    ResponseEntity<ApiError> invalidTask(InvalidTaskException ex) {
        return error(HttpStatus.BAD_REQUEST, INVALID_DATA, Map.of(ex.getField(), ex.getMessage()));
    }

    /** Bean Validation do DTO (@NotBlank, @Size, @NotNull). */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> invalid(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(e -> errors.putIfAbsent(e.getField(), e.getDefaultMessage()));
        return error(HttpStatus.BAD_REQUEST, INVALID_DATA, errors);
    }

    /** JSON ausente, malformado ou com tipo errado (ex.: "priority":"URGENT", "status":{}). */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiError> unreadable(HttpMessageNotReadableException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (ex.getCause() instanceof MismatchedInputException mie && fieldName(mie) != null) {
            errors.put(fieldName(mie), describe(mie.getTargetType()));
        } else {
            errors.put("body", "corpo da requisição ausente ou com JSON malformado");
        }
        return error(HttpStatus.BAD_REQUEST, INVALID_DATA, errors);
    }

    /** Parâmetro de URL com tipo errado (ex.: GET /api/tasks/abc). */
    @ExceptionHandler(TypeMismatchException.class)
    ResponseEntity<ApiError> typeMismatch(TypeMismatchException ex) {
        String field = Objects.requireNonNullElse(ex.getPropertyName(), "parameter");
        return error(HttpStatus.BAD_REQUEST, INVALID_DATA, Map.of(field, describe(ex.getRequiredType())));
    }

    /**
     * Demais erros. Exceções do Spring MVC já sabem seu status (404 rota inexistente, 405, 415...);
     * qualquer outra coisa é um erro inesperado: registra no log e responde 500 sem detalhes.
     */
    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> other(Exception ex) {
        if (ex instanceof ErrorResponse errorResponse) {
            HttpStatusCode status = errorResponse.getStatusCode();
            return error(status, messageFor(status), Map.of());
        }
        log.error("Erro inesperado ao processar a requisição", ex);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno do servidor. Tente novamente mais tarde.", Map.of());
    }

    private static ResponseEntity<ApiError> error(HttpStatusCode status, String message, Map<String, String> errors) {
        return ResponseEntity.status(status).body(new ApiError(Instant.now(), status.value(), message, errors));
    }

    private static String fieldName(JsonMappingException ex) {
        return ex.getPath().stream()
                .map(JsonMappingException.Reference::getFieldName)
                .filter(Objects::nonNull)
                .reduce((first, last) -> last)
                .orElse(null);
    }

    private static String describe(Class<?> type) {
        if (type != null && type.isEnum()) {
            String allowed = Arrays.stream(type.getEnumConstants()).map(String::valueOf).collect(Collectors.joining(", "));
            return "valor inválido; use um de: " + allowed;
        }
        if (type != null && Number.class.isAssignableFrom(type)) {
            return "deve ser um número";
        }
        return "tipo de valor inválido";
    }

    private static String messageFor(HttpStatusCode status) {
        return switch (status.value()) {
            case 404 -> "Recurso não encontrado";
            case 405 -> "Método HTTP não suportado para este recurso";
            case 406 -> "Formato de resposta não suportado";
            case 415 -> "Tipo de conteúdo não suportado; use application/json";
            default -> status.is4xxClientError() ? "Requisição inválida" : "Erro interno do servidor. Tente novamente mais tarde.";
        };
    }
}
