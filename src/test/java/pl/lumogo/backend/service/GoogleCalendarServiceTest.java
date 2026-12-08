package pl.lumogo.backend.service;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;
import pl.lumogo.backend.model.CalendarConnection;
import pl.lumogo.backend.repository.CalendarConnectionRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

class GoogleCalendarServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-08T12:00:00Z");
    private static final String USER = "anna@example.com";
    private final CalendarConnectionRepository repository = mock(CalendarConnectionRepository.class);
    private final CalendarTokenCipher cipher = new CalendarTokenCipher(
        "unit-test-calendar-encryption-key-123456", "unit-test-jwt-secret-0123456789");
    private final RestTemplate restTemplate = new RestTemplate();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
    private final GoogleCalendarService service = new GoogleCalendarService(
        repository, cipher, restTemplate, "client-id", "client-secret", "postmessage",
        Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void exchangesServerAuthCodeAndPersistsOnlyEncryptedTokens() {
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().string(containsString("code=server-auth-code")))
            .andExpect(content().string(containsString("grant_type=authorization_code")))
            .andRespond(withSuccess("""
                {"access_token":"access-secret","refresh_token":"refresh-secret","expires_in":3600,"token_type":"Bearer"}
                """, MediaType.APPLICATION_JSON));
        when(repository.findByUserEmail(USER)).thenReturn(Optional.empty());

        service.exchangeAuthorizationCode(USER, "server-auth-code");

        var saved = org.mockito.ArgumentCaptor.forClass(CalendarConnection.class);
        verify(repository).save(saved.capture());
        assertThat(cipher.decrypt(saved.getValue().getEncryptedAccessToken())).isEqualTo("access-secret");
        assertThat(cipher.decrypt(saved.getValue().getEncryptedRefreshToken())).isEqualTo("refresh-secret");
        assertThat(saved.getValue().getEncryptedAccessToken()).doesNotContain("access-secret");
        assertThat(saved.getValue().getAccessTokenExpiresAt()).isEqualTo(NOW.plusSeconds(3600));
        server.verify();
    }

    @Test
    void refreshesExpiredAccessTokenAndReturnsPrimaryCalendarBusyPeriods() {
        CalendarConnection connection = new CalendarConnection(USER, cipher.encrypt("old-access"),
            cipher.encrypt("refresh-secret"), NOW.minusSeconds(1));
        when(repository.findByUserEmail(USER)).thenReturn(Optional.of(connection));
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().string(containsString("grant_type=refresh_token")))
            .andRespond(withSuccess("""
                {"access_token":"new-access","expires_in":3600,"token_type":"Bearer"}
                """, MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://www.googleapis.com/calendar/v3/freeBusy"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header("Authorization", "Bearer new-access"))
            .andRespond(withSuccess("""
                {"calendars":{"primary":{"busy":[
                  {"start":"2026-12-08T13:00:00Z","end":"2026-12-08T14:00:00Z"}
                ]}}}
                """, MediaType.APPLICATION_JSON));

        var response = service.getBusy(USER,
            OffsetDateTime.parse("2026-12-08T00:00:00Z"),
            OffsetDateTime.parse("2026-12-09T00:00:00Z"));

        assertThat(response.busy).hasSize(1);
        assertThat(response.busy.get(0).start).isEqualTo("2026-12-08T13:00:00Z");
        assertThat(response.busy.get(0).end).isEqualTo("2026-12-08T14:00:00Z");
        assertThat(cipher.decrypt(connection.getEncryptedAccessToken())).isEqualTo("new-access");
        assertThat(connection.getAccessTokenExpiresAt()).isEqualTo(NOW.plusSeconds(3600));
        verify(repository).save(connection);
        server.verify();
    }

    @Test
    void retriesFreeBusyOnceAfterAnUnauthorizedAccessToken() {
        CalendarConnection connection = new CalendarConnection(USER, cipher.encrypt("old-access"),
            cipher.encrypt("refresh-secret"), NOW.plusSeconds(3600));
        when(repository.findByUserEmail(USER)).thenReturn(Optional.of(connection));
        server.expect(requestTo("https://www.googleapis.com/calendar/v3/freeBusy"))
            .andExpect(header("Authorization", startsWith("Bearer ")))
            .andRespond(withStatus(org.springframework.http.HttpStatus.UNAUTHORIZED));
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
            .andRespond(withSuccess("""
                {"access_token":"new-access","expires_in":3600,"token_type":"Bearer"}
                """, MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://www.googleapis.com/calendar/v3/freeBusy"))
            .andExpect(header("Authorization", startsWith("Bearer ")))
            .andRespond(withSuccess("""
                {"calendars":{"primary":{"busy":[]}}}
                """, MediaType.APPLICATION_JSON));

        var response = service.getBusy(USER,
            OffsetDateTime.parse("2026-12-08T00:00:00Z"),
            OffsetDateTime.parse("2026-12-09T00:00:00Z"));

        assertThat(response.busy).isEmpty();
        server.verify();
    }

    @Test
    void doesNotDeleteConnectionForOAuthClientConfigurationErrors() {
        CalendarConnection connection = new CalendarConnection(USER, cipher.encrypt("old-access"),
            cipher.encrypt("refresh-secret"), NOW.minusSeconds(1));
        when(repository.findByUserEmail(USER)).thenReturn(Optional.of(connection));
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
            .andRespond(withStatus(org.springframework.http.HttpStatus.UNAUTHORIZED)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":\"invalid_client\"}"));

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.getBusy(USER,
                OffsetDateTime.parse("2026-12-08T00:00:00Z"),
                OffsetDateTime.parse("2026-12-09T00:00:00Z")))
            .isInstanceOf(ResponseStatusException.class)
            .hasMessageContaining("502");

        verify(repository, never()).delete(connection);
        server.verify();
    }

    @Test
    void deletesConnectionOnlyWhenGoogleRejectsRefreshToken() {
        CalendarConnection connection = new CalendarConnection(USER, cipher.encrypt("old-access"),
            cipher.encrypt("revoked-refresh"), NOW.minusSeconds(1));
        when(repository.findByUserEmail(USER)).thenReturn(Optional.of(connection));
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
            .andRespond(withStatus(org.springframework.http.HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":\"invalid_grant\"}"));

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.getBusy(USER,
                OffsetDateTime.parse("2026-12-08T00:00:00Z"),
                OffsetDateTime.parse("2026-12-09T00:00:00Z")))
            .isInstanceOf(ResponseStatusException.class)
            .hasMessageContaining("409");

        verify(repository).delete(connection);
        server.verify();
    }
}
