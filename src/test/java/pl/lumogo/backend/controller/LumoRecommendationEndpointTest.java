package pl.lumogo.backend.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;
import pl.lumogo.backend.service.WeatherConditionService;
import pl.lumogo.backend.service.WeatherConditionService.BestWindowResponse;
import pl.lumogo.backend.service.WeatherConditionService.LumoRecommendationResponse;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class LumoRecommendationEndpointTest {

    @Autowired
    private MockMvc mvc;

    @MockBean
    private WeatherConditionService weatherConditionService;

    @Test
    void lumoEndpointIsPublicAndReturnsRecommendationWithWindowData() throws Exception {
        var window = new BestWindowResponse("2026-11-10", "14:00", "15:30", 90, 90,
            "Bardzo dobre", 12.0, 5.0, 0, null, 50.0, 19.9);
        when(weatherConditionService.getLumoRecommendation(50.0, 19.9, java.time.LocalDate.parse("2026-11-10"), 90))
            .thenReturn(new LumoRecommendationResponse(window,
                "Lumo poleca aktywność od 14:00 do 15:30. Warunki: bardzo dobre (90/100), temperatura 12.0°C, wiatr 5.0 km/h i 0% szansy opadów."));

        mvc.perform(get("/api/recommendations/lumo")
                .param("lat", "50.0")
                .param("lon", "19.9")
                .param("date", "2026-11-10")
                .param("durationMinutes", "90"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.recommendation").value(org.hamcrest.Matchers.containsString("14:00")))
            .andExpect(jsonPath("$.start").value("14:00"))
            .andExpect(jsonPath("$.end").value("15:30"))
            .andExpect(jsonPath("$.score").value(90))
            .andExpect(jsonPath("$.temperatureC").value(12.0))
            .andExpect(jsonPath("$.precipitationProbability").value(0));
    }
}
