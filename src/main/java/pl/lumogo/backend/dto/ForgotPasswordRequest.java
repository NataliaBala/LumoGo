package pl.lumogo.backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Żądanie linku do resetu hasła")
public class ForgotPasswordRequest {

    @Schema(description = "Adres e-mail konta", example = "anna@example.com")
    private String email;

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }
}
