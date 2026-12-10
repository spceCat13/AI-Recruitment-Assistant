package kz.turan.hireville.service;

import kz.turan.hireville.dto.RegisterRequestDTO;
import kz.turan.hireville.dto.RegisterResponseDTO;
import kz.turan.hireville.entity.UserEntity;
import kz.turan.hireville.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import kz.turan.hireville.dto.LoginRequestDTO;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;

    public RegisterResponseDTO registerUser(RegisterRequestDTO request) {
        String name = request.getName().strip();
        String email = request.getEmail().strip().toLowerCase(Locale.ROOT);
        String password = request.getPassword();

        String passwordHash = passwordEncoder.encode(password);
        UserEntity user = userRepository.save(
                new UserEntity(name, email, passwordHash)
        );

        return toProfile(user);
    }

    public RegisterResponseDTO login(LoginRequestDTO request) {
        String email = request.getEmail().strip().toLowerCase(Locale.ROOT);
        String password = request.getPassword();

        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BadCredentialsException("Неверная почта или пароль");
        }

        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(email, password)
        );

        Long userId = Long.valueOf(authentication.getName());

        return findProfile(userId)
                .orElseThrow(() -> new BadCredentialsException("Неверная почта или пароль"));
    }

    public Optional<RegisterResponseDTO> findProfile(Long userId) {
        return userRepository.findById(userId).map(this::toProfile);
    }

    private RegisterResponseDTO toProfile(UserEntity user) {
        return new RegisterResponseDTO(user.getId(), user.getName(), user.getEmail());
    }
}