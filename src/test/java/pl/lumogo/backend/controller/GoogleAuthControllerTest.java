package pl.lumogo.backend.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import pl.lumogo.backend.dto.AuthResponse;
import pl.lumogo.backend.service.GoogleAuthService;
import pl.lumogo.backend.service.InvalidGoogleIdTokenException;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class GoogleAuthControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockBean
    private GoogleAuthService googleAuthService;

    @Test
    void googleEndpointIsPublicAndReturnsAuthTokens() throws Exception {
        AuthResponse response = new AuthResponse("success", "Google login")
            .withTokens("access-token", "refresh-token", 3600);
        when(googleAuthService.signInOrRegister("google-id-token")).thenReturn(response);

        mvc.perform(post("/api/auth/google")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"idToken\":\"google-id-token\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").value("access-token"))
            .andExpect(jsonPath("$.refreshToken").value("refresh-token"));

        verify(googleAuthService).signInOrRegister("google-id-token");
    }

    @Test
    void googleEndpointRejectsBlankIdToken() throws Exception {
        when(googleAuthService.signInOrRegister(" ")).thenThrow(new InvalidGoogleIdTokenException());

        mvc.perform(post("/api/auth/google")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"idToken\":\" \"}"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_GOOGLE_TOKEN"));
    }
}
