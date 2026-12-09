package kz.turan.hireville.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import kz.turan.hireville.dto.LoginRequestDTO;
import kz.turan.hireville.dto.RegisterRequestDTO;
import kz.turan.hireville.dto.RegisterResponseDTO;
import kz.turan.hireville.service.AuthService;
import kz.turan.hireville.service.AuthSessionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final AuthSessionService authSessionService;

    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken token)
    {
        return Map.of("headerName", token.getHeaderName(), "token", token.getToken());
    }

    @PostMapping("/register")
    public ResponseEntity<RegisterResponseDTO> registerUser(
            @Valid @RequestBody RegisterRequestDTO request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    )
    {
        RegisterResponseDTO profile = authService.registerUser(request);
        authSessionService.open(profile.getId(), httpRequest, httpResponse);

        return ResponseEntity.status(HttpStatus.CREATED).body(profile);
    }

    @PostMapping("/login")
    public ResponseEntity<RegisterResponseDTO> login(
            @Valid @RequestBody LoginRequestDTO request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        RegisterResponseDTO profile = authService.login(request);
        authSessionService.open(profile.getId(), httpRequest, httpResponse);

        return ResponseEntity.ok(profile);
    }
}