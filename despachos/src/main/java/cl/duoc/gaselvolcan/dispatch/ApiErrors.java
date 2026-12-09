package cl.duoc.gaselvolcan.dispatch;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ApiErrors {
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<DispatchModels.ErrorInfo> status(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode())
            .body(new DispatchModels.ErrorInfo(exception.getReason() == null ? "Solicitud inválida" : exception.getReason()));
    }
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<DispatchModels.ErrorInfo> validation(MethodArgumentNotValidException exception) {
        String message = exception.getBindingResult().getFieldErrors().stream().findFirst()
            .map(e -> e.getField() + ": " + e.getDefaultMessage()).orElse("Datos inválidos");
        return ResponseEntity.badRequest().body(new DispatchModels.ErrorInfo(message));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<DispatchModels.ErrorInfo> unreadable() {
        return ResponseEntity.badRequest().body(new DispatchModels.ErrorInfo("El cuerpo de la solicitud no es válido"));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<DispatchModels.ErrorInfo> conflict() {
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(new DispatchModels.ErrorInfo("La operación entra en conflicto con un registro existente"));
    }
}
