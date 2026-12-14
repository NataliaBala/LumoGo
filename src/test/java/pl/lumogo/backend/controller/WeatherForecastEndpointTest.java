package pl.lumogo.backend.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import pl.lumogo.backend.service.TemperatureUnit;
import pl.lumogo.backend.service.WeatherConditionService;
import pl.lumogo.backend.service.WeatherConditionService.DailyForecast;
import pl.lumogo.backend.service.WeatherConditionService.WeatherForecastResponse;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class WeatherForecastEndpointTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @MockBean
    private WeatherConditionService weatherConditionService;

    @Test
    void forecastEndpointIsPublicAndReturnsDailyForecast() throws Exception {
        when(weatherConditionService.getWeatherForecast(50.06, 19.94))
            .thenReturn(new WeatherForecastResponse(50.06, 19.94, List.of(
                new DailyForecast("2026-11-09", 3, 12.3, 5.0, 20,
                    "2026-11-09T07:00", "2026-11-09T16:00", 13.3)
            )));

        mvc.perform(get("/api/weather/forecast").param("lat", "50.06").param("lon", "19.94"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.latitude").value(50.06))
            .andExpect(jsonPath("$.longitude").value(19.94))
            .andExpect(jsonPath("$.forecast[0].date").value("2026-11-09"))
            .andExpect(jsonPath("$.forecast[0].weatherCode").value(3))
            .andExpect(jsonPath("$.forecast[0].maxTemperatureC").value(12.3))
            .andExpect(jsonPath("$.forecast[0].minTemperatureC").value(5.0))
            .andExpect(jsonPath("$.forecast[0].precipitationProbabilityMax").value(20))
            .andExpect(jsonPath("$.forecast[0].sunrise").value("2026-11-09T07:00"))
            .andExpect(jsonPath("$.forecast[0].sunset").value("2026-11-09T16:00"))
            .andExpect(jsonPath("$.forecast[0].windSpeedMaxKmh").value(13.3));
    }

    @Test
    void forecastUsesTemperatureUnitSavedOnAuthenticatedAccount() throws Exception {
        String registerResponse = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"firstName":"Forecast","email":"forecast-%s@example.com","password":"Haslo!xyz","passwordConfirm":"Haslo!xyz"}
                    """.formatted(java.util.UUID.randomUUID())))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
        JsonNode registration = json.readTree(registerResponse);
        String token = registration.get("token").asText();

        mvc.perform(put("/api/preferences")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"defaultDuration\":30,\"favoriteActivities\":\"\",\"temperatureUnit\":\"F\"}"))
            .andExpect(status().isOk());

        when(weatherConditionService.getWeatherForecast(null, null, TemperatureUnit.F))
            .thenReturn(new WeatherForecastResponse(52.22, 21.01, List.of(
                new DailyForecast("2026-12-10", 3, 10.0, 0.0, 20,
                    "2026-12-10T07:00", "2026-12-10T16:00", 10.0)
            ), TemperatureUnit.F));

        mvc.perform(get("/api/weather/forecast").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.temperatureUnit").value("F"))
            .andExpect(jsonPath("$.forecast[0].maxTemperatureC").value(10.0))
            .andExpect(jsonPath("$.forecast[0].maxTemperature").value(50.0))
            .andExpect(jsonPath("$.forecast[0].minTemperature").value(32.0))
            .andExpect(jsonPath("$.forecast[0].temperatureUnit").value("F"));
    }
}
