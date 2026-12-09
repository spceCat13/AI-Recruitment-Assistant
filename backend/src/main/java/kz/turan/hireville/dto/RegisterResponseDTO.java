package kz.turan.hireville.dto;


import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter
@AllArgsConstructor
public class RegisterResponseDTO {

    private final Long id;
    private final String name;
    private final String email;
}