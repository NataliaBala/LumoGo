package pl.lumogo.backend.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class PasswordResetEndpointTest {

    private static final Pattern TOKEN_PATTERN = Pattern.compile("[?&]token=([A-Za-z0-9_-]+)");

    @Autowired
    private MockMvc mvc;

    @MockBean
    private JavaMailSender mailSender;

    @Test
    void resetLinkChangesPasswordAndCanOnlyBeUsedOnce() throws Exception {
        String email = "reset-" + UUID.randomUUID() + "@example.com";
        MvcResult registration = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"firstName":"Anna","email":"%s","password":"Haslo!xyz"}
                    """.formatted(email)))
            .andExpect(status().isOk())
            .andReturn();
        String oldRefreshToken = new com.fasterxml.jackson.databind.ObjectMapper()
            .readTree(registration.getResponse().getContentAsString()).path("refreshToken").asText();

        mvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\"}".formatted(email)))
            .andExpect(status().isAccepted());

        var messageCaptor = org.mockito.ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(messageCaptor.capture());
        Matcher matcher = TOKEN_PATTERN.matcher(messageCaptor.getValue().getText());
        assertThat(matcher.find()).isTrue();
        String token = matcher.group(1);

        mvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"token":"%s","newPassword":"Nowe!haslo"}
                    """.formatted(token)))
            .andExpect(status().isNoContent());

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"Nowe!haslo\"}".formatted(email)))
            .andExpect(status().isOk());
        mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"%s\"}".formatted(oldRefreshToken)))
            .andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"token":"%s","newPassword":"Kolejne!haslo"}
                    """.formatted(token)))
            .andExpect(status().isBadRequest());
    }

    @Test
    void forgotPasswordDoesNotRevealUnknownAccounts() throws Exception {
        String unknownEmail = "unknown-" + UUID.randomUUID() + "@example.com";
        MvcResult result = mvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\"}".formatted(unknownEmail)))
            .andExpect(status().isAccepted())
            .andReturn();

        assertThat(result.getResponse().getContentAsString()).isEmpty();
        verifyNoInteractions(mailSender);
    }

    @Test
    void resetPasswordRejectsWeakPassword() throws Exception {
        mvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"arbitrary-token\",\"newPassword\":\"weak\"}"))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(mailSender);
    }
}
