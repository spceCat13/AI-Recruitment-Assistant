package kz.turan.hireville.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateProfileRequestDTO {

    @Size(max = 100)
    @Pattern(regexp = "(?sU).*\\S.*", message = "Имя не должно быть пустым")
    private String name;

    @Email(message = "Укажи корректный email")
    @Size(max = 254)
    @Pattern(regexp = "(?sU).*\\S.*", message = "Email не должен быть пустым")
    private String email;

    @AssertTrue(message = "Передай имя или email")
    public boolean isAnyFieldProvided() {
        return name != null || email != null;
    }
}