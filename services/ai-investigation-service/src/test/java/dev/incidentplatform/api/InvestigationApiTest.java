package dev.incidentplatform.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** End-to-end through HTTP with the default fake model (no credentials, no network). */
@SpringBootTest
@AutoConfigureMockMvc
class InvestigationApiTest {

    static final String VALID = """
            {"service":"event-consumer","symptom":"Kafka consumer lag increased",
             "windowStart":"2026-12-01T10:00:00Z","windowEnd":"2026-12-01T10:30:00Z",
             "scenarioId":"lag-slow-consumer-01"}""";

    @Autowired
    MockMvc mvc;
    @Autowired
    JsonMapper json;

    /** Acceptance test 1. */
    @Test
    void validRequestIsAccepted() throws Exception {
        mvc.perform(post("/api/v1/investigations").contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isAccepted())
                .andExpect(header().string("Location", startsWith("/api/v1/investigations/inv_")))
                .andExpect(jsonPath("$.investigationId").value(startsWith("inv_")))
                .andExpect(jsonPath("$.status").value("QUEUED"));
    }

    /** Acceptance test 2: OWNER EXERCISE. Needs the rule in IncidentWindowRules. */
    @Test
    @Disabled("OWNER EXERCISE M1: implement windowEnd > windowStart, then remove @Disabled")
    void invalidWindowReturns400WithFieldError() throws Exception {
        String endBeforeStart = VALID.replace("10:30:00Z", "09:30:00Z");
        mvc.perform(post("/api/v1/investigations").contentType(MediaType.APPLICATION_JSON).content(endBeforeStart))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("windowEnd"))
                .andExpect(jsonPath("$.errors[0].message").value("must be after windowStart"));
    }

    @Test
    void missingFieldsAndUnknownScenarioReturnProblemDetails() throws Exception {
        mvc.perform(post("/api/v1/investigations").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type", "application/problem+json"))
                .andExpect(jsonPath("$.type").value("https://incident-platform.local/problems/validation"))
                .andExpect(jsonPath("$.correlationId").exists())
                .andExpect(jsonPath("$.errors.length()").value(5));

        mvc.perform(post("/api/v1/investigations").contentType(MediaType.APPLICATION_JSON)
                        .content(VALID.replace("lag-slow-consumer-01", "no-such-scenario")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("scenarioId"));

        mvc.perform(post("/api/v1/investigations").contentType(MediaType.APPLICATION_JSON).content("{nope"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("https://incident-platform.local/problems/malformed-request"));
    }

    /** Acceptance test 3. */
    @Test
    void unknownIdReturns404() throws Exception {
        mvc.perform(get("/api/v1/investigations/inv_doesnotexist"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    /** Acceptance test 4 + 8: full fake-model run, then review rules. */
    @Test
    void fakeModelRunCompletesWithGroundedReportThenAcceptsOneReview() throws Exception {
        String id = submit();

        await().atMost(Duration.ofSeconds(5)).until(() -> !fetch(id).get("status").stringValue().matches("QUEUED|RUNNING"));
        JsonNode r = fetch(id);

        assertThat(r.get("status").stringValue()).isEqualTo("COMPLETED");
        assertThat(r.get("outcome").stringValue()).isEqualTo("ROOT_CAUSE_IDENTIFIED");
        assertThat(r.at("/hypotheses/0/category").stringValue()).isEqualTo("SLOW_PROCESSING");
        assertThat(r.at("/hypotheses/0/evidenceIds/0").stringValue()).isEqualTo("EV-1");
        assertThat(r.at("/evidence/0/id").stringValue()).isEqualTo("EV-1");
        assertThat(r.at("/evidence/0/tool").stringValue()).isEqualTo("get_consumer_metrics");
        assertThat(r.at("/model/provider").stringValue()).isEqualTo("fake");
        assertThat(r.at("/model/promptVersion").stringValue()).isEqualTo("investigate-v1");
        assertThat(r.at("/review/status").stringValue()).isEqualTo("PENDING");
        assertThat(r.get("validationIssues").size()).isZero();
        assertThat(r.get("windowStart")).isNull(); // timestamps live under "request"
        assertThat(r.at("/request/windowStart").stringValue()).isEqualTo("2026-12-01T10:00:00Z");

        String review = "{\"decision\":\"ACCEPTED\",\"reviewer\":\"sonal\",\"notes\":\"matches the lag graph\"}";
        mvc.perform(post("/api/v1/investigations/" + id + "/review").contentType(MediaType.APPLICATION_JSON).content(review))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.decision").value("ACCEPTED"));
        mvc.perform(post("/api/v1/investigations/" + id + "/review").contentType(MediaType.APPLICATION_JSON).content(review))
                .andExpect(status().isConflict());
        assertThat(fetch(id).at("/review/status").stringValue()).isEqualTo("ACCEPTED");
    }

    @Test
    void correlationIdIsEchoedAndStoredOnInvestigation() throws Exception {
        var res = mvc.perform(post("/api/v1/investigations").header("X-Correlation-Id", "demo-123")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(header().string("X-Correlation-Id", "demo-123"))
                .andReturn();
        String id = json.readTree(res.getResponse().getContentAsString()).get("investigationId").stringValue();
        assertThat(fetch(id).get("correlationId").stringValue()).isEqualTo("demo-123");
    }

    @Test
    void healthIsUpAndShowsNoDetails() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
    }

    private String submit() throws Exception {
        var res = mvc.perform(post("/api/v1/investigations").contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isAccepted()).andReturn();
        return json.readTree(res.getResponse().getContentAsString()).get("investigationId").stringValue();
    }

    private JsonNode fetch(String id) throws Exception {
        var res = mvc.perform(get("/api/v1/investigations/" + id)).andExpect(status().isOk()).andReturn();
        return json.readTree(res.getResponse().getContentAsString());
    }
}
