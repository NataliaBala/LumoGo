package pl.lumogo.backend.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.lumogo.backend.dto.CalendarAuthorizationCodeRequest;
import pl.lumogo.backend.service.GoogleCalendarService;
import pl.lumogo.backend.service.GoogleCalendarService.BusyResponse;
import pl.lumogo.backend.service.GoogleCalendarService.CalendarStatus;

import java.time.OffsetDateTime;

@RestController
@RequestMapping("/api/calendar")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Google Calendar", description = "Połączenie Google Calendar i odczyt zajętości")
public class CalendarController {

    private final GoogleCalendarService calendarService;

    public CalendarController(GoogleCalendarService calendarService) {
        this.calendarService = calendarService;
    }

    @PostMapping("/oauth/exchange")
    @Operation(summary = "Wymień Google serverAuthCode na tokeny Calendar")
    public ResponseEntity<Void> exchangeAuthorizationCode(
        @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt,
        @RequestBody CalendarAuthorizationCodeRequest request
    ) {
        calendarService.exchangeAuthorizationCode(jwt.getSubject(), request.getAuthorizationCode());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/status")
    @Operation(summary = "Sprawdź, czy użytkownik ma połączony Google Calendar")
    public ResponseEntity<CalendarStatus> status(@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(calendarService.status(jwt.getSubject()));
    }

    @GetMapping("/busy")
    @Operation(summary = "Pobierz przedziały zajętości głównego kalendarza")
    public ResponseEntity<BusyResponse> busy(
        @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime timeMin,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime timeMax
    ) {
        return ResponseEntity.ok(calendarService.getBusy(jwt.getSubject(), timeMin, timeMax));
    }

    @DeleteMapping
    @Operation(summary = "Odłącz Google Calendar bieżącego użytkownika")
    public ResponseEntity<Void> disconnect(@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        calendarService.disconnect(jwt.getSubject());
        return ResponseEntity.noContent().build();
    }
}
