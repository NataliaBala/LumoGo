package pl.lumogo.backend.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class WidgetStreakTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Test
    void backfillingYesterdayRestoresStreakAndSameDayActivitiesCountOnce() throws Exception {
        String token = registerAndGetToken();
        LocalDate today = LocalDate.now();

        saveActivity(token, today);
        saveActivity(token, today.minusDays(2));
        getWidgetStatus(token).andExpect(jsonPath("$.streakDays").value(1));

        saveActivity(token, today.minusDays(1));
        getWidgetStatus(token).andExpect(jsonPath("$.streakDays").value(3));

        saveActivity(token, today.minusDays(1));
        getWidgetStatus(token).andExpect(jsonPath("$.streakDays").value(3));
    }

    private String registerAndGetToken() throws Exception {
        String response = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"firstName":"Streak","email":"streak-%s@example.com","password":"Haslo!xyz","passwordConfirm":"Haslo!xyz"}
                    """.formatted(java.util.UUID.randomUUID())))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
        JsonNode body = json.readTree(response);
        return body.get("token").asText();
    }

    private void saveActivity(String token, LocalDate date) throws Exception {
        mvc.perform(post("/api/activities")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"activityEmoji":"🏃","activityLabel":"Running","activityDate":"%s"}
                    """.formatted(date)))
            .andExpect(status().isCreated());
    }

    private org.springframework.test.web.servlet.ResultActions getWidgetStatus(String token) throws Exception {
        return mvc.perform(get("/api/widget/status").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk());
    }
}
