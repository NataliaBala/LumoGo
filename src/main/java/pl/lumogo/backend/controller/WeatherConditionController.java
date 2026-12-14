package pl.lumogo.backend.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import pl.lumogo.backend.service.WeatherConditionService;
import pl.lumogo.backend.service.WeatherConditionService.WeatherConditionResponse;
import pl.lumogo.backend.service.WeatherConditionService.BestWindowResponse;
import pl.lumogo.backend.service.WeatherConditionService.LumoRecommendationResponse;
import pl.lumogo.backend.service.WeatherConditionService.WeatherForecastResponse;
import pl.lumogo.backend.service.PreferencesService;
import pl.lumogo.backend.service.TemperatureUnit;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDate;

@RestController
@RequestMapping("/api")
@Tag(name = "Weather", description = "Warunki pogodowe i współczynnik przydatności do biegania")
public class WeatherConditionController {

    private final WeatherConditionService weatherConditionService;
    private final PreferencesService preferencesService;

    public WeatherConditionController(WeatherConditionService weatherConditionService,
                                      PreferencesService preferencesService) {
        this.weatherConditionService = weatherConditionService;
        this.preferencesService = preferencesService;
    }

    @GetMapping("/conditions/today")
    @Operation(summary = "Warunki pogodowe na dzisiaj", description = "Zwraca temperaturę, prędkość wiatru, wilgotność, AQI oraz ocenę przydatności do biegania (0-100). Domyślnie: Warszawa.")
    @ApiResponse(responseCode = "200", description = "Warunki pogodowe pobrane pomyślnie")
    public ResponseEntity<WeatherConditionResponse> getTodayConditions(
        @RequestParam(required = false) @Parameter(description = "Szerokość geograficzna (domyślnie 52.2297 - Warszawa)") Double lat,
        @RequestParam(required = false) @Parameter(description = "Długość geograficzna (domyślnie 21.0122 - Warszawa)") Double lon,
        @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt
    ) {
        TemperatureUnit unit = temperatureUnit(jwt);
        return ResponseEntity.ok(unit == TemperatureUnit.C
            ? weatherConditionService.getTodayConditions(lat, lon)
            : weatherConditionService.getTodayConditions(lat, lon, unit));
    }

    @GetMapping("/weather/forecast")
    @Operation(summary = "Prognoza pogody na 7 dni", description = "Zwraca dzienną prognozę pogody, domyślnie dla Warszawy.")
    @ApiResponse(responseCode = "200", description = "Prognoza pogody pobrana pomyślnie")
    @ApiResponse(responseCode = "503", description = "Prognoza niedostępna")
    public ResponseEntity<WeatherForecastResponse> getWeatherForecast(
        @RequestParam(required = false) @Parameter(description = "Szerokość geograficzna (domyślnie Warszawa)") Double lat,
        @RequestParam(required = false) @Parameter(description = "Długość geograficzna (domyślnie Warszawa)") Double lon,
        @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt
    ) {
        TemperatureUnit unit = temperatureUnit(jwt);
        return ResponseEntity.ok(unit == TemperatureUnit.C
            ? weatherConditionService.getWeatherForecast(lat, lon)
            : weatherConditionService.getWeatherForecast(lat, lon, unit));
    }

    @GetMapping("/conditions/best-window")
    @Operation(summary = "Najlepsze okno na aktywność w danym dniu",
        description = "Na podstawie prognozy godzinowej (temperatura, wilgotność, wiatr, szansa opadów, AQI). "
            + "Okno zaczyna się o pełnej godzinie między 6:00 a 22:00 czasu lokalnego. Data: od dziś do 4 dni naprzód.")
    @ApiResponse(responseCode = "200", description = "Najlepsze okno")
    @ApiResponse(responseCode = "400", description = "Nieprawidłowa data lub długość")
    @ApiResponse(responseCode = "422", description = "Na dziś nie zostało już okno tej długości")
    public ResponseEntity<BestWindowResponse> getBestWindow(
        @RequestParam(required = false) @Parameter(description = "Szerokość geograficzna (domyślnie Warszawa)") Double lat,
        @RequestParam(required = false) @Parameter(description = "Długość geograficzna (domyślnie Warszawa)") Double lon,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Parameter(description = "Dzień, np. 2026-11-10") LocalDate date,
        @RequestParam(defaultValue = "30") @Parameter(description = "Długość aktywności w minutach (15-240)") int durationMinutes,
        @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt
    ) {
        TemperatureUnit unit = temperatureUnit(jwt);
        return ResponseEntity.ok(unit == TemperatureUnit.C
            ? weatherConditionService.findBestWindow(lat, lon, date, durationMinutes)
            : weatherConditionService.findBestWindow(lat, lon, date, durationMinutes, unit));
    }

    @GetMapping("/recommendations/lumo")
    @Operation(summary = "Dynamiczna rekomendacja Lumo",
        description = "Zwraca rekomendowane okno oraz tekstową rekomendację obliczoną na podstawie prognozy pogody.")
    @ApiResponse(responseCode = "200", description = "Rekomendacja wyliczona")
    @ApiResponse(responseCode = "400", description = "Nieprawidłowa data lub długość aktywności")
    @ApiResponse(responseCode = "422", description = "Brak dostępnego okna na aktywność w wybranym dniu")
    public ResponseEntity<LumoRecommendationResponse> getLumoRecommendation(
        @RequestParam(required = false) @Parameter(description = "Szerokość geograficzna (domyślnie Warszawa)") Double lat,
        @RequestParam(required = false) @Parameter(description = "Długość geograficzna (domyślnie Warszawa)") Double lon,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Parameter(description = "Dzień, np. 2026-11-10") LocalDate date,
        @RequestParam(defaultValue = "30") @Parameter(description = "Długość aktywności w minutach (15-240)") int durationMinutes,
        @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt
    ) {
        TemperatureUnit unit = temperatureUnit(jwt);
        return ResponseEntity.ok(unit == TemperatureUnit.C
            ? weatherConditionService.getLumoRecommendation(lat, lon, date, durationMinutes)
            : weatherConditionService.getLumoRecommendation(lat, lon, date, durationMinutes, unit));
    }

    private TemperatureUnit temperatureUnit(Jwt jwt) {
        return preferencesService.getTemperatureUnit(jwt == null ? null : jwt.getSubject());
    }
}