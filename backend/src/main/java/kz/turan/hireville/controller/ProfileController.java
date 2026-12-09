package kz.turan.hireville.controller;

import kz.turan.hireville.dto.ChangePasswordRequestDTO;
import kz.turan.hireville.dto.RegisterResponseDTO;
import kz.turan.hireville.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import kz.turan.hireville.dto.UpdateProfileRequestDTO;
import kz.turan.hireville.service.ProfileService;

@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
public class ProfileController {

    private final AuthService authService;
    private final ProfileService profileService;


    @GetMapping
    public ResponseEntity<RegisterResponseDTO> getProfile(@AuthenticationPrincipal Long userId)
    {
        return ResponseEntity.of(authService.findProfile(userId));
    }

    @PostMapping("/change-password")
    public ResponseEntity<Void> changePassword(
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody ChangePasswordRequestDTO request
    ) {
        if (!profileService.changePassword(userId, request)) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.noContent().build();
    }

    @PatchMapping
    public ResponseEntity<RegisterResponseDTO> updateProfile(
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody UpdateProfileRequestDTO request
    ) {
        return ResponseEntity.of(profileService.updateProfile(userId, request));
    }
}