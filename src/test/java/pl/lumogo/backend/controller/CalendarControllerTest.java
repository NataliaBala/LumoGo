package pl.lumogo.backend.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import pl.lumogo.backend.service.GoogleCalendarService;
import pl.lumogo.backend.service.GoogleCalendarService.BusyPeriod;
import pl.lumogo.backend.service.GoogleCalendarService.BusyResponse;
import pl.lumogo.backend.service.GoogleCalendarService.CalendarStatus;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class CalendarControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockBean
    private GoogleCalendarService calendarService;

    @Test
    void calendarEndpointsRequireAuthenticatedUser() throws Exception {
        mvc.perform(get("/api/calendar/status")).andExpect(status().isUnauthorized());
    }

    @Test
    void exchangeUsesAuthenticatedUserAndAuthorizationCode() throws Exception {
        mvc.perform(post("/api/calendar/oauth/exchange")
                .with(jwt().jwt(jwt -> jwt.subject("anna@example.com")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"authorizationCode\":\"google-server-auth-code\"}"))
            .andExpect(status().isNoContent());

        verify(calendarService).exchangeAuthorizationCode("anna@example.com", "google-server-auth-code");
    }

    @Test
    void statusReturnsConnectionForAuthenticatedUser() throws Exception {
        when(calendarService.status("anna@example.com"))
            .thenReturn(new CalendarStatus(true, Instant.parse("2026-12-08T13:00:00Z")));

        mvc.perform(get("/api/calendar/status")
                .with(jwt().jwt(jwt -> jwt.subject("anna@example.com"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.connected").value(true))
            .andExpect(jsonPath("$.accessTokenExpiresAt").value("2026-12-08T13:00:00Z"));
    }

    @Test
    void busyUsesRequestedRangeForAuthenticatedUser() throws Exception {
        OffsetDateTime from = OffsetDateTime.parse("2026-12-08T00:00:00Z");
        OffsetDateTime to = OffsetDateTime.parse("2026-12-09T00:00:00Z");
        when(calendarService.getBusy("anna@example.com", from, to))
            .thenReturn(new BusyResponse(List.of(new BusyPeriod("2026-12-08T13:00:00Z", "2026-12-08T14:00:00Z"))));

        mvc.perform(get("/api/calendar/busy")
                .with(jwt().jwt(jwt -> jwt.subject("anna@example.com")))
                .param("timeMin", from.toString())
                .param("timeMax", to.toString()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.busy[0].start").value("2026-12-08T13:00:00Z"))
            .andExpect(jsonPath("$.busy[0].end").value("2026-12-08T14:00:00Z"));
    }

    @Test
    void disconnectRemovesCalendarForAuthenticatedUser() throws Exception {
        mvc.perform(delete("/api/calendar")
                .with(jwt().jwt(jwt -> jwt.subject("anna@example.com"))))
            .andExpect(status().isNoContent());

        verify(calendarService).disconnect("anna@example.com");
    }
}
