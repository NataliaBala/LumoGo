package pl.lumogo.backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Wymiana refresh tokena na nową parę tokenów")
public class RefreshTokenRequest {

    @Schema(description = "Refresh token otrzymany przy logowaniu lub rejestracji")
    private String refreshToken;

    public String getRefreshToken() {
        return refreshToken;
    }

    public void setRefreshToken(String refreshToken) {
        this.refreshToken = refreshToken;
    }
}
