package kz.turan.hireville.exception;

import kz.turan.hireville.controller.ResumeController;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice(assignableTypes = ResumeController.class)
public class ResumeExceptionHandler {

    @ExceptionHandler(ResumeApiException.class)
    public ResponseEntity<Map<String, String>> handleResumeError(
            ResumeApiException exception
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
            String message = error.getDefaultMessage();
            fieldErrors.putIfAbsent(
                    error.getField(),
                    message == null ? "Некорректное значение" : message
            );
        });

        return ResponseEntity.badRequest().body(Map.of(
                "code", "VALIDATION_ERROR",
                "message", "Проверь поля запроса",
                "fieldErrors", fieldErrors
        ));
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<Map<String, String>> handleMissingFiles() {
        return ResponseEntity.badRequest().body(Map.of(
                "code", "INVALID_FILE_COUNT",
                "message", "Выберите от 1 до 10 файлов и передайте их в поле files"
        ));
    }
}