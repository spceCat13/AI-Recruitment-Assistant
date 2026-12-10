package kz.turan.hireville.controller;

import jakarta.validation.Valid;
import kz.turan.hireville.dto.HhDTO;
import kz.turan.hireville.exception.HhApiException;
import kz.turan.hireville.service.HhService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/hh/sources")
@RequiredArgsConstructor
public class HhController {

    private final HhService service;

    @GetMapping
    public HhDTO.Page list(@AuthenticationPrincipal Long ownerId,
                           @Valid @ModelAttribute HhDTO.Query query) {
        return service.list(ownerId, query);
    }

    @PostMapping
    public ResponseEntity<HhDTO.Source> create(
            @AuthenticationPrincipal Long ownerId, @Valid @RequestBody HhDTO.CreateSource request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(ownerId, request));
    }

    @PatchMapping("/{id}")
    public HhDTO.Source update(
            @AuthenticationPrincipal Long ownerId, @PathVariable("id") Long id,
            @RequestBody HhDTO.UpdateSource request
    ) {
        return service.update(ownerId, id, request);
    }

    @PostMapping("/{id}/import")
    public HhDTO.ImportResult importNow(@AuthenticationPrincipal Long ownerId,
                                        @PathVariable("id") Long id) {
        return service.importNow(ownerId, id);
    }

    @ExceptionHandler(HhApiException.class)
    public ResponseEntity<Map<String, String>> handleError(HhApiException exception) {
        return ResponseEntity.status(exception.getStatus()).body(
                Map.of("code", exception.getCode(), "message", exception.getMessage())
        );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidation() {
        return ResponseEntity.badRequest().body(
                Map.of("code", "VALIDATION_ERROR", "message", "Проверь поля запроса")
        );
    }
}