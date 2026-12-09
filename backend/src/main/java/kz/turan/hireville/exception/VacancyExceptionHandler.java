package kz.turan.hireville.exception;

import kz.turan.hireville.controller.VacancyController;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice(assignableTypes = VacancyController.class)
public class VacancyExceptionHandler {

    @ExceptionHandler(VacancyApiException.class)
    public ResponseEntity<Map<String, String>> handleVacancyError(
            VacancyApiException exception
    ) {
        return ResponseEntity.status(exception.getStatus()).body(Map.of(
                "code", exception.getCode(),
                "message", exception.getMessage()
        ));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(
            MethodArgumentNotValidException exception
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();

        exception.getBindingResult().getFieldErrors().forEach(error -> {
            String field = error.getField().equals("anyFieldProvided")
                    ? "request"
                    : error.getField();
            String message = error.getDefaultMessage();

            fieldErrors.putIfAbsent(
                    field, message == null ? "Некорректное значение" : message
            );
        });

        return ResponseEntity.badRequest().body(Map.of(
                "code", "VALIDATION_ERROR",
                "message", "Проверь поля запроса",
                "fieldErrors", fieldErrors
        ));
    }
}