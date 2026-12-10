package kz.turan.hireville.exception;

public class InvalidCurrentPasswordException extends RuntimeException {

    public InvalidCurrentPasswordException() {
        super("Текущий пароль указан неверно");
    }
}