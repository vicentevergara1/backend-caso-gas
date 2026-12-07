package cl.duoc.gaselvolcan.exception;

import cl.duoc.gaselvolcan.dto.ApiModels;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class ApiErrors {
    private static final Logger log = LoggerFactory.getLogger(ApiErrors.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiModels.ErrorResponse> validation(MethodArgumentNotValidException ex) {
        String detail = ex.getBindingResult().getFieldErrors().stream()
            .map(error -> error.getField() + ": " + error.getDefaultMessage())
            .findFirst().orElse("Datos inválidos");
        return ResponseEntity.badRequest().body(new ApiModels.ErrorResponse(detail));
    }
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<ApiModels.ErrorResponse> known(ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode())
            .body(new ApiModels.ErrorResponse(ex.getReason() == null ? "Solicitud inválida" : ex.getReason()));
    }
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiModels.ErrorResponse> unreadableBody(HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest()
            .body(new ApiModels.ErrorResponse("Cuerpo de la solicitud inválido"));
    }
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ApiModels.ErrorResponse> invalidParameter(MethodArgumentTypeMismatchException ex) {
        return ResponseEntity.badRequest()
            .body(new ApiModels.ErrorResponse("Parámetro inválido: " + ex.getName()));
    }
    @ExceptionHandler(BadCredentialsException.class)
    ResponseEntity<ApiModels.ErrorResponse> credentials(BadCredentialsException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ApiModels.ErrorResponse("Credenciales incorrectas"));
    }
    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ApiModels.ErrorResponse> notFound(NoResourceFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(new ApiModels.ErrorResponse("Recurso no encontrado"));
    }
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<ApiModels.ErrorResponse> methodNotAllowed(HttpRequestMethodNotSupportedException ex) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
            .body(new ApiModels.ErrorResponse("Método no permitido"));
    }
    @ExceptionHandler(ErrorResponseException.class)
    ResponseEntity<ApiModels.ErrorResponse> springError(ErrorResponseException ex) {
        String detail = ex.getBody().getDetail();
        return ResponseEntity.status(ex.getStatusCode())
            .body(new ApiModels.ErrorResponse(detail == null ? "Solicitud inválida" : detail));
    }
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiModels.ErrorResponse> integrity(DataIntegrityViolationException ex) {
        log.warn("Violación de integridad de datos");
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(new ApiModels.ErrorResponse("El dato entra en conflicto con otro existente"));
    }
    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiModels.ErrorResponse> unexpected(Exception ex) {
        log.error("Error no controlado en la API", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(new ApiModels.ErrorResponse("Error interno del servidor"));
    }
}
