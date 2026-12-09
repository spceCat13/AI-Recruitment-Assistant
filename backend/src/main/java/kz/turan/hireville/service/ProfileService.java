package kz.turan.hireville.service;

import kz.turan.hireville.dto.RegisterResponseDTO;
import kz.turan.hireville.dto.UpdateProfileRequestDTO;
import kz.turan.hireville.entity.UserEntity;
import kz.turan.hireville.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import kz.turan.hireville.dto.ChangePasswordRequestDTO;
import kz.turan.hireville.exception.InvalidCurrentPasswordException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ProfileService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;


    @Transactional
    public Optional<RegisterResponseDTO> updateProfile(
            Long userId,
            UpdateProfileRequestDTO request
    ) {
        return userRepository.findByIdForUpdate(userId).map(user -> {
            if (request.getName() != null) {
                user.changeName(request.getName().strip());
            }
            if (request.getEmail() != null) {
                user.changeEmail(request.getEmail().strip().toLowerCase(Locale.ROOT));
            }
            return toProfile(user);
        });
    }

    @Transactional
    public boolean changePassword(Long userId, ChangePasswordRequestDTO request) {
        Optional<UserEntity> result = userRepository.findByIdForUpdate(userId);

        if (result.isEmpty()) {
            return false;
        }

        UserEntity user = result.get();
        String currentPassword = request.getCurrentPassword();

        if (currentPassword.getBytes(StandardCharsets.UTF_8).length > 72
                || !passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new InvalidCurrentPasswordException();
        }

        String newHash = passwordEncoder.encode(request.getNewPassword());
        user.changePasswordHash(newHash);
        return true;
    }

    private RegisterResponseDTO toProfile(UserEntity user) {
        return new RegisterResponseDTO(user.getId(), user.getName(), user.getEmail());
    }
}