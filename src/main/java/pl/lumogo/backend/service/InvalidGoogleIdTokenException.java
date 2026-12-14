package pl.lumogo.backend.service;

public class InvalidGoogleIdTokenException extends RuntimeException {

    public InvalidGoogleIdTokenException() {
        super("Google ID token jest nieprawidłowy lub niezweryfikowany");
    }

    public InvalidGoogleIdTokenException(Throwable cause) {
        super("Google ID token jest nieprawidłowy lub niezweryfikowany", cause);
    }
}
