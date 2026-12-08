package pl.lumogo.backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Ustawienie nowego hasła z użyciem jednorazowego tokena")
public class ResetPasswordRequest {

    @Schema(description = "Token z linku resetującego")
    private String token;

    @Schema(description = "Nowe hasło (min. 8 znaków, wielka litera, znak specjalny)", example = "Nowe!haslo")
    private String newPassword;

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getNewPassword() {
        return newPassword;
    }

    public void setNewPassword(String newPassword) {
        this.newPassword = newPassword;
    }
}
