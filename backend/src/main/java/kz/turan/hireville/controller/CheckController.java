package kz.turan.hireville.controller;

import jakarta.validation.Valid;
import kz.turan.hireville.dto.CheckDTO;
import kz.turan.hireville.exception.CheckApiException;
import kz.turan.hireville.service.CheckService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.DeleteMapping;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/checks")
@RequiredArgsConstructor
public class CheckController {

    private final CheckService service;

    @PostMapping
    public ResponseEntity<CheckDTO.Started> start(
            @AuthenticationPrincipal Long ownerId,
            @Valid @RequestBody CheckDTO.StartRequest request
    ) {
        return ResponseEntity.accepted().body(service.start(ownerId, request));
    }

    @GetMapping
    public CheckDTO.Page list(
            @AuthenticationPrincipal Long ownerId,
            @Valid @ModelAttribute CheckDTO.Query query
    ) {
        return service.list(ownerId, query);
    }

    @GetMapping("/{id}")
    public CheckDTO.Details get(
            @AuthenticationPrincipal Long ownerId,
            @PathVariable("id") Long id
    ) {
        return service.get(ownerId, id);
    }

    @PostMapping("/{id}/retry")
    public ResponseEntity<CheckDTO.Retried> retry(
            @AuthenticationPrincipal Long ownerId,
            @PathVariable("id") Long id
    ) {
        return ResponseEntity.accepted().body(service.retry(ownerId, id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal Long ownerId,
            @PathVariable("id") Long id
    ) {
        service.delete(ownerId, id);
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(CheckApiException.class)
    public ResponseEntity<Map<String, String>> checkError(CheckApiException exception) {
        return ResponseEntity.status(exception.getStatus()).body(
                Map.of("code", exception.getCode(), "message", exception.getMessage())
        );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> validationError(MethodArgumentNotValidException exception) {
        Map<String, String> fields = new LinkedHashMap<>();
        exception.getBindingResult().getFieldErrors().forEach(error ->
                fields.putIfAbsent(error.getField(), error.getDefaultMessage() == null
                        ? "Некорректное значение" : error.getDefaultMessage()));

        return ResponseEntity.badRequest().body(Map.of(
                "code", "VALIDATION_ERROR", "message", "Проверь поля запроса", "fieldErrors", fields
        ));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> invalidJson() {
        return ResponseEntity.badRequest().body(
                Map.of("code", "VALIDATION_ERROR", "message", "Проверь JSON запроса")
        );
    }
}