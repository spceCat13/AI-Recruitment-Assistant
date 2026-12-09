package kz.turan.hireville.controller;

import jakarta.validation.Valid;
import kz.turan.hireville.dto.ResumeDTO;
import kz.turan.hireville.service.ResumeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/resumes")
@RequiredArgsConstructor
public class ResumeController {

    private final ResumeService resumeService;

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResumeDTO.UploadResponse upload(
            @AuthenticationPrincipal Long ownerId,
            @RequestParam("files") List<MultipartFile> files
    ) {
        return resumeService.upload(ownerId, files);
    }

    @GetMapping
    public ResumeDTO.ListResponse list(
            @AuthenticationPrincipal Long ownerId,
            @ModelAttribute ResumeDTO.Query query
    ) {
        return resumeService.list(ownerId, query);
    }

    @GetMapping("/{id}")
    public ResumeDTO.Details get(
            @AuthenticationPrincipal Long ownerId,
            @PathVariable Long id
    ) {
        return resumeService.get(ownerId, id);
    }

    @PatchMapping("/{id}")
    public ResumeDTO.Details updateName(
            @AuthenticationPrincipal Long ownerId,
            @PathVariable Long id,
            @Valid @RequestBody ResumeDTO.UpdateName request
    ) {
        return resumeService.updateName(ownerId, id, request.getCandidateName());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal Long ownerId,
            @PathVariable Long id
    ) {
        resumeService.delete(ownerId, id);
        return ResponseEntity.noContent().build();
    }
}