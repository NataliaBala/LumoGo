package pl.lumogo.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;
import pl.lumogo.backend.model.CalendarConnection;
import pl.lumogo.backend.repository.CalendarConnectionRepository;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class GoogleCalendarService {

    private static final String GOOGLE_TOKEN_URL = "https://oauth2.googleapis.com/token";
    private static final String GOOGLE_FREE_BUSY_URL = "https://www.googleapis.com/calendar/v3/freeBusy";
    private static final Duration ACCESS_TOKEN_REFRESH_MARGIN = Duration.ofMinutes(1);
    private static final Duration MAX_BUSY_RANGE = Duration.ofDays(31);

    private final CalendarConnectionRepository repository;
    private final CalendarTokenCipher tokenCipher;
    private final RestTemplate restTemplate;
    private final String clientId;
    private final String clientSecret;
    private final String redirectUri;
    private final Clock clock;

    @Autowired
    public GoogleCalendarService(
        CalendarConnectionRepository repository,
        CalendarTokenCipher tokenCipher,
        RestTemplate restTemplate,
        @Value("${app.google.client-id:}") String clientId,
        @Value("${app.google.client-secret:}") String clientSecret,
        @Value("${app.google.redirect-uri:postmessage}") String redirectUri
    ) {
        this(repository, tokenCipher, restTemplate, clientId, clientSecret, redirectUri, Clock.systemUTC());
    }

    GoogleCalendarService(
        CalendarConnectionRepository repository,
        CalendarTokenCipher tokenCipher,
        RestTemplate restTemplate,
        String clientId,
        String clientSecret,
        String redirectUri,
        Clock clock
    ) {
        this.repository = repository;
        this.tokenCipher = tokenCipher;
        this.restTemplate = restTemplate;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.redirectUri = redirectUri;
        this.clock = clock;
    }

    public CalendarStatus status(String userEmail) {
        return repository.findByUserEmail(userEmail)
            .map(connection -> new CalendarStatus(true, connection.getAccessTokenExpiresAt()))
            .orElseGet(() -> new CalendarStatus(false, null));
    }

    public void exchangeAuthorizationCode(String userEmail, String authorizationCode) {
        requireConfiguration();
        if (authorizationCode == null || authorizationCode.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "authorizationCode jest wymagany");
        }

        JsonNode tokens;
        try {
            tokens = postForm(Map.of(
                "code", authorizationCode,
                "client_id", clientId,
                "client_secret", clientSecret,
                "redirect_uri", redirectUri,
                "grant_type", "authorization_code"
            ));
        } catch (HttpClientErrorException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Kod autoryzacyjny Google jest nieprawidłowy lub wygasł");
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Nie udało się połączyć z Google OAuth", ex);
        }

        String accessToken = requiredText(tokens, "access_token");
        long expiresIn = requiredLong(tokens, "expires_in");
        CalendarConnection previous = repository.findByUserEmail(userEmail).orElse(null);
        String refreshToken = optionalText(tokens, "refresh_token");
        if (refreshToken == null && previous != null) {
            refreshToken = tokenCipher.decrypt(previous.getEncryptedRefreshToken());
        }
        if (refreshToken == null) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                "Google nie zwrócił refresh tokena; ponów zgodę na dostęp do kalendarza");
        }

        Instant expiresAt = clock.instant().plusSeconds(expiresIn);
        if (previous == null) {
            repository.save(new CalendarConnection(userEmail, tokenCipher.encrypt(accessToken),
                tokenCipher.encrypt(refreshToken), expiresAt));
        } else {
            previous.updateTokens(tokenCipher.encrypt(accessToken), tokenCipher.encrypt(refreshToken), expiresAt);
            repository.save(previous);
        }
    }

    public BusyResponse getBusy(String userEmail, OffsetDateTime timeMin, OffsetDateTime timeMax) {
        if (timeMin == null || timeMax == null || !timeMax.isAfter(timeMin)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "timeMin i timeMax są wymagane, a timeMax musi być późniejsze");
        }
        if (Duration.between(timeMin, timeMax).compareTo(MAX_BUSY_RANGE) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Zakres zajętości nie może przekraczać 31 dni");
        }

        CalendarConnection connection = repository.findByUserEmail(userEmail)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Kalendarz Google nie jest połączony"));
        String accessToken = getValidAccessToken(connection);
        JsonNode response;
        try {
            response = requestBusy(accessToken, timeMin, timeMax);
        } catch (HttpClientErrorException.Unauthorized ex) {
            accessToken = refreshAccessToken(connection);
            try {
                response = requestBusy(accessToken, timeMin, timeMax);
            } catch (RestClientException retryException) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Google odrzucił zapytanie FreeBusy po odświeżeniu tokena", retryException);
            }
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Nie udało się pobrać zajętości z Google Calendar", ex);
        }

        JsonNode busyPeriods = response == null ? null : response.path("calendars").path("primary").path("busy");
        if (busyPeriods == null || !busyPeriods.isArray()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Google zwrócił nieprawidłową odpowiedź FreeBusy");
        }
        List<BusyPeriod> busy = new ArrayList<>(busyPeriods.size());
        for (JsonNode period : busyPeriods) {
            String start = optionalText(period, "start");
            String end = optionalText(period, "end");
            if (start == null || end == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Google zwrócił nieprawidłowy przedział zajętości");
            }
            busy.add(new BusyPeriod(start, end));
        }
        return new BusyResponse(busy);
    }

    public void disconnect(String userEmail) {
        repository.deleteByUserEmail(userEmail);
    }

    private String getValidAccessToken(CalendarConnection connection) {
        if (connection.getAccessTokenExpiresAt().isAfter(clock.instant().plus(ACCESS_TOKEN_REFRESH_MARGIN))) {
            return tokenCipher.decrypt(connection.getEncryptedAccessToken());
        }

        return refreshAccessToken(connection);
    }

    private String refreshAccessToken(CalendarConnection connection) {
        requireConfiguration();
        String refreshToken = tokenCipher.decrypt(connection.getEncryptedRefreshToken());
        JsonNode tokens;
        try {
            tokens = postForm(Map.of(
                "refresh_token", refreshToken,
                "client_id", clientId,
                "client_secret", clientSecret,
                "grant_type", "refresh_token"
            ));
        } catch (HttpClientErrorException ex) {
            if (isInvalidGrant(ex)) {
                repository.delete(connection);
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Dostęp do Google Calendar wygasł; połącz kalendarz ponownie");
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                "Google odrzucił żądanie odświeżenia tokena Calendar", ex);
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Nie udało się odświeżyć tokena Google Calendar", ex);
        }

        String accessToken = requiredText(tokens, "access_token");
        long expiresIn = requiredLong(tokens, "expires_in");
        String newRefreshToken = optionalText(tokens, "refresh_token");
        connection.updateTokens(tokenCipher.encrypt(accessToken),
            newRefreshToken == null ? connection.getEncryptedRefreshToken() : tokenCipher.encrypt(newRefreshToken),
            clock.instant().plusSeconds(expiresIn));
        repository.save(connection);
        return accessToken;
    }

    private JsonNode requestBusy(String accessToken, OffsetDateTime timeMin, OffsetDateTime timeMax) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        headers.setContentType(MediaType.APPLICATION_JSON);
        Map<String, Object> body = Map.of(
            "timeMin", timeMin.toString(),
            "timeMax", timeMax.toString(),
            "items", List.of(Map.of("id", "primary"))
        );
        return restTemplate.postForObject(
            GOOGLE_FREE_BUSY_URL, new HttpEntity<>(body, headers), JsonNode.class);
    }

    private static boolean isInvalidGrant(HttpClientErrorException exception) {
        return exception.getResponseBodyAsString().matches("(?s).*\"error\"\\s*:\\s*\"invalid_grant\".*");
    }

    private JsonNode postForm(Map<String, String> values) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        values.forEach(form::add);
        ResponseEntity<JsonNode> response = restTemplate.exchange(
            GOOGLE_TOKEN_URL, HttpMethod.POST, new HttpEntity<>(form, headers), JsonNode.class);
        if (response.getBody() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Google OAuth zwrócił pustą odpowiedź");
        }
        return response.getBody();
    }

    private void requireConfiguration() {
        if (clientId.isBlank() || clientSecret.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Integracja Google Calendar nie jest skonfigurowana");
        }
    }

    private static String requiredText(JsonNode node, String field) {
        String value = optionalText(node, field);
        if (value == null) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Google OAuth nie zwrócił wymaganego pola " + field);
        }
        return value;
    }

    private static String optionalText(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() || value.asText().isBlank() ? null : value.asText();
    }

    private static long requiredLong(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (!value.canConvertToLong() || value.asLong() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Google OAuth zwrócił nieprawidłowe pole " + field);
        }
        return value.asLong();
    }

    public static class CalendarStatus {
        public final boolean connected;
        public final Instant accessTokenExpiresAt;

        public CalendarStatus(boolean connected, Instant accessTokenExpiresAt) {
            this.connected = connected;
            this.accessTokenExpiresAt = accessTokenExpiresAt;
        }
    }

    public static class BusyResponse {
        public final List<BusyPeriod> busy;

        public BusyResponse(List<BusyPeriod> busy) {
            this.busy = busy;
        }
    }

    public static class BusyPeriod {
        public final String start;
        public final String end;

        public BusyPeriod(String start, String end) {
            this.start = start;
            this.end = end;
        }
    }
}
