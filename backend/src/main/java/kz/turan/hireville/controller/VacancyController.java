package kz.turan.hireville.controller;

import jakarta.validation.Valid;
import kz.turan.hireville.dto.VacancyDTO;
import kz.turan.hireville.service.VacancyService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/vacancies")
@RequiredArgsConstructor
public class VacancyController {

    private final VacancyService vacancyService;

    @PostMapping
    public ResponseEntity<VacancyDTO.DetailsResponse> create(
            @AuthenticationPrincipal Long ownerId,
            @Valid @RequestBody VacancyDTO.CreateRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(vacancyService.create(ownerId, request));
    }

    @GetMapping
    public VacancyDTO.ListResponse list(
            @AuthenticationPrincipal Long ownerId,
            @ModelAttribute VacancyDTO.ListQuery query
    ) {
        return vacancyService.list(ownerId, query);
    }

    @GetMapping("/{id}")
    public VacancyDTO.DetailsResponse get(
            @AuthenticationPrincipal Long ownerId,
            @PathVariable Long id
    ) {
        return vacancyService.get(ownerId, id);
    }

    @PatchMapping("/{id}")
    public VacancyDTO.DetailsResponse update(
            @AuthenticationPrincipal Long ownerId,
            @PathVariable Long id,
            @Valid @RequestBody VacancyDTO.UpdateRequest request
    ) {
        return vacancyService.update(ownerId, id, request);
    }
}