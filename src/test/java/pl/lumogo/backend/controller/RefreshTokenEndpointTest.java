package pl.lumogo.backend.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class RefreshTokenEndpointTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Test
    void refreshRotatesRefreshTokenAndReturnsNewAccessToken() throws Exception {
        String email = "refresh-" + UUID.randomUUID() + "@example.com";
        MvcResult registration = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"firstName":"Anna","email":"%s","password":"Haslo!xyz"}
                    """.formatted(email)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.refreshToken").isNotEmpty())
            .andExpect(jsonPath("$.expiresIn").isNumber())
            .andReturn();

        JsonNode registered = json.readTree(registration.getResponse().getContentAsString());
        String oldRefreshToken = registered.path("refreshToken").asText();
        String oldAccessToken = registered.path("token").asText();

        MvcResult refreshedResult = mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(java.util.Map.of("refreshToken", oldRefreshToken))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.refreshToken").isNotEmpty())
            .andExpect(jsonPath("$.expiresIn").isNumber())
            .andReturn();
        JsonNode refreshed = json.readTree(refreshedResult.getResponse().getContentAsString());
        String newRefreshToken = refreshed.path("refreshToken").asText();
        assertThat(refreshed.path("token").asText()).isNotEqualTo(oldAccessToken);
        assertThat(newRefreshToken).isNotEqualTo(oldRefreshToken);

        mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(java.util.Map.of("refreshToken", oldRefreshToken))))
            .andExpect(status().isBadRequest());

        mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(java.util.Map.of("refreshToken", newRefreshToken))))
            .andExpect(status().isOk());
    }

    @Test
    void resetPasswordRevokesExistingRefreshTokens() throws Exception {
        String email = "refresh-reset-" + UUID.randomUUID() + "@example.com";
        MvcResult registration = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"firstName":"Anna","email":"%s","password":"Haslo!xyz"}
                    """.formatted(email)))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode registered = json.readTree(registration.getResponse().getContentAsString());
        String refreshToken = registered.path("refreshToken").asText();
        String accessToken = registered.path("token").asText();

        mvc.perform(post("/api/auth/change-password")
                .header("Authorization", "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"currentPassword":"Haslo!xyz","newPassword":"Nowe!haslo"}
                    """))
            .andExpect(status().isNoContent());
        mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(java.util.Map.of("refreshToken", refreshToken))))
            .andExpect(status().isBadRequest());
    }
}
