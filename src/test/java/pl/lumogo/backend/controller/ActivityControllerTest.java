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

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ActivityControllerTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Test
    void plusLogsCompletedActivityAndFutureDatesAreRejected() throws Exception {
        String token = register();
        LocalDate yesterday = LocalDate.now().minusDays(1);

        mvc.perform(post("/api/activities")
                .header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(activityBody(yesterday)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.activityDate").value(yesterday.toString()))
            .andExpect(jsonPath("$.sourcePlanId").doesNotExist());

        mvc.perform(get("/api/activities").header("Authorization", bearer(token)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)))
            .andExpect(jsonPath("$[0].activityLabel").value("Running"));

        mvc.perform(post("/api/activities")
                .header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(activityBody(LocalDate.now().plusDays(1))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void confirmingPlanLogsItOnceAndPlanShowsCompleted() throws Exception {
        String token = register();
        LocalDate yesterday = LocalDate.now().minusDays(1);
        String plan = mvc.perform(post("/api/plans")
                .header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"activityEmoji":"🚶","activityLabel":"Walking","dateLabel":"Yesterday","startTime":"09:00","endTime":"09:30","plannedDate":"%s"}
                    """.formatted(yesterday)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.completed").value(false))
            .andReturn()
            .getResponse()
            .getContentAsString();
        long planId = json.readTree(plan).get("id").asLong();

        String firstLog = mvc.perform(post("/api/plans/" + planId + "/complete")
                .header("Authorization", bearer(token)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.activityDate").value(yesterday.toString()))
            .andReturn()
            .getResponse()
            .getContentAsString();

        String repeatedLog = mvc.perform(post("/api/plans/" + planId + "/complete")
                .header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"activityDate\":\"" + LocalDate.now() + "\"}"))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();

        org.junit.jupiter.api.Assertions.assertEquals(
            json.readTree(firstLog).get("id").asLong(),
            json.readTree(repeatedLog).get("id").asLong());

        mvc.perform(get("/api/plans").header("Authorization", bearer(token)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].completed").value(true));

        mvc.perform(get("/api/activities").header("Authorization", bearer(token)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void plansDoNotCountAsCompletedUntilConfirmedAndConfirmationIsOwnerScoped() throws Exception {
        String ownerToken = register();
        String otherToken = register();
        String plan = mvc.perform(post("/api/plans")
                .header("Authorization", bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"activityEmoji":"🚴","activityLabel":"Cycling","dateLabel":"Today","startTime":"10:00","endTime":"10:30","plannedDate":"%s"}
                    """.formatted(LocalDate.now())))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
        long planId = json.readTree(plan).get("id").asLong();

        mvc.perform(get("/api/widget/status").header("Authorization", bearer(ownerToken)))
            .andExpect(jsonPath("$.streakDays").value(0));
        mvc.perform(post("/api/plans/" + planId + "/complete").header("Authorization", bearer(otherToken)))
            .andExpect(status().isNotFound());
        mvc.perform(post("/api/plans/" + planId + "/complete").header("Authorization", bearer(ownerToken)))
            .andExpect(status().isCreated());
        mvc.perform(get("/api/widget/status").header("Authorization", bearer(ownerToken)))
            .andExpect(jsonPath("$.streakDays").value(1));
    }

    private String register() throws Exception {
        String response = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"firstName":"Activity","email":"activity-%s@example.com","password":"Haslo!xyz","passwordConfirm":"Haslo!xyz"}
                    """.formatted(java.util.UUID.randomUUID())))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
        JsonNode body = json.readTree(response);
        return body.get("token").asText();
    }

    private static String activityBody(LocalDate date) {
        return """
            {"activityEmoji":"🏃","activityLabel":"Running","activityDate":"%s"}
            """.formatted(date);
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }
}
