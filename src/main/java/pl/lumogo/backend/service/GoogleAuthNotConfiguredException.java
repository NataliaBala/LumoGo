package pl.lumogo.backend.service;

public class GoogleAuthNotConfiguredException extends RuntimeException {

    public GoogleAuthNotConfiguredException() {
        super("Logowanie Google nie jest skonfigurowane");
    }
}
