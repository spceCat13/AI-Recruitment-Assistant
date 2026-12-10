package kz.turan.hireville.controller;

import jakarta.validation.Valid;
import kz.turan.hireville.dto.AcceptedCandidateDTO;
import kz.turan.hireville.exception.AcceptedCandidateException;
import kz.turan.hireville.service.AcceptedCandidateService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AcceptedCandidateController {

    private final AcceptedCandidateService service;

    @GetMapping("/accepted-candidates")
    public AcceptedCandidateDTO.Page list(
            @AuthenticationPrincipal Long ownerId,
            @Valid @ModelAttribute AcceptedCandidateDTO.Query query
    ) {
        return service.list(ownerId, query);
    }

    @PutMapping("/vacancies/{id}/accepted-candidates/{resumeId}")
    public AcceptedCandidateDTO.Item accept(
            @AuthenticationPrincipal Long ownerId,
            @PathVariable("id") Long vacancyId,
            @PathVariable("resumeId") Long resumeId
    ) {
        return service.accept(ownerId, vacancyId, resumeId);
    }

    @DeleteMapping("/vacancies/{id}/accepted-candidates/{resumeId}")
    public ResponseEntity<Void> cancel(
            @AuthenticationPrincipal Long ownerId,
            @PathVariable("id") Long vacancyId,
            @PathVariable("resumeId") Long resumeId
    ) {
        service.cancel(ownerId, vacancyId, resumeId);
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(AcceptedCandidateException.class)
    public ResponseEntity<Map<String, String>> handleError(AcceptedCandidateException exception) {
        return ResponseEntity.status(exception.getStatus()).body(
                Map.of("code", exception.getCode(), "message", exception.getMessage())
        );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleInvalidQuery() {
        return ResponseEntity.badRequest().body(
                Map.of("code", "VALIDATION_ERROR", "message", "Проверь параметры списка")
        );
    }
}