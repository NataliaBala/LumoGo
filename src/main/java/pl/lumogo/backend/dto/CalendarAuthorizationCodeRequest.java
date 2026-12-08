package pl.lumogo.backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Kod autoryzacyjny Google Calendar otrzymany przez aplikację mobilną")
public class CalendarAuthorizationCodeRequest {

    @Schema(description = "Google serverAuthCode", requiredMode = Schema.RequiredMode.REQUIRED)
    private String authorizationCode;

    public String getAuthorizationCode() {
        return authorizationCode;
    }

    public void setAuthorizationCode(String authorizationCode) {
        this.authorizationCode = authorizationCode;
    }
}
