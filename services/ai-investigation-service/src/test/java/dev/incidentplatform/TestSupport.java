package dev.incidentplatform;

import java.time.Instant;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

import dev.incidentplatform.investigation.IncidentRequest;
import tools.jackson.databind.json.JsonMapper;

/** Shared fixtures for plain unit tests (no Spring context). */
public final class TestSupport {

    public static final String SCENARIO = "lag-slow-consumer-01";
    public static final Instant START = Instant.parse("2026-12-01T10:00:00Z");
    public static final Instant END = Instant.parse("2026-12-01T10:30:00Z");

    private TestSupport() {
    }

    public static JsonMapper json() {
        return JsonMapper.builder().build();
    }

    public static Validator validator() {
        return Validation.buildDefaultValidatorFactory().getValidator();
    }

    public static IncidentRequest request() {
        return new IncidentRequest("event-consumer", "Kafka consumer lag increased", START, END, SCENARIO);
    }
}
