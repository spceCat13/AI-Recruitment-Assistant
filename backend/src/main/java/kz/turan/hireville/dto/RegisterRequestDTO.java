package kz.turan.hireville.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import jakarta.validation.constraints.AssertTrue;
import java.nio.charset.StandardCharsets;

@Getter
@Setter
public class RegisterRequestDTO {
    @NotBlank @Size(max = 100) private String name;

    @NotBlank @Email @Size(max = 254) private String email;

    @NotBlank @Size(min = 8) private String password;

    @AssertTrue(message = "Пароль должен занимать не более 72 байт в UTF-8")
    public boolean isPasswordLengthValid() {
        return password == null
                || password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}