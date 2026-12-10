package kz.turan.hireville.exception;

import kz.turan.hireville.controller.AuthController;
import kz.turan.hireville.controller.ProfileController;
import org.postgresql.util.PSQLException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice(assignableTypes = {AuthController.class, ProfileController.class})
public class AuthExceptionHandler {

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<Map<String, String>> handleBadCredentials() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                "code", "INVALID_CREDENTIALS",
                "message", "Неверная почта или пароль"
        ));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(
            MethodArgumentNotValidException exception
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();

        exception.getBindingResult().getFieldErrors().forEach(error -> {
            String field = switch (error.getField()) {
                case "passwordLengthValid" -> "password";
                case "newPasswordLengthValid" -> "newPassword";
                default -> error.getField();
            };

            String message = error.getDefaultMessage();
            fieldErrors.putIfAbsent(field, message == null ? "Некорректное значение" : message);
        });

        return ResponseEntity.badRequest().body(Map.of(
                "code", "VALIDATION_ERROR",
                "message", "Проверь поля формы",
                "fieldErrors", fieldErrors
        ));
    }

    @ExceptionHandler(PSQLException.class)
    public ResponseEntity<Map<String, Object>> handlePostgresError(
            PSQLException exception
    ) throws PSQLException {
        var error = exception.getServerErrorMessage();

        if ("23505".equals(exception.getSQLState())
                && error != null
                && "ux_users_email_lower".equals(error.getConstraint())) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "code", "EMAIL_ALREADY_EXISTS",
                    "message", "Этот email уже используется",
                    "fieldErrors", Map.of("email", "Этот email уже используется")
            ));
        }

        throw exception;
    }

    @ExceptionHandler(InvalidCurrentPasswordException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidCurrentPassword(
            InvalidCurrentPasswordException exception
    ) {
        return ResponseEntity.badRequest().body(Map.of(
                "code", "INVALID_CURRENT_PASSWORD",
                "message", exception.getMessage(),
                "fieldErrors", Map.of("currentPassword", exception.getMessage())
        ));
    }
}