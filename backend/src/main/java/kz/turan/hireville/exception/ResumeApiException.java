package kz.turan.hireville.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class ResumeApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public ResumeApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }
}