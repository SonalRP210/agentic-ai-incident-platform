package dev.incidentplatform.investigation;

import static dev.incidentplatform.TestSupport.START;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

class IncidentWindowRulesTest {

    @Test
    void acceptsThirtyMinuteWindow() {
        assertThat(IncidentWindowRules.validate(START, START.plus(Duration.ofMinutes(30)))).isEmpty();
    }

    @Test
    void rejectsWindowLongerThanSixHours() {
        assertThat(IncidentWindowRules.validate(START, START.plus(Duration.ofHours(7))))
                .extracting(FieldViolation::field)
                .containsExactly("windowEnd");
    }

    @Test
    @Disabled("OWNER EXERCISE M1: implement the rule in IncidentWindowRules, then remove @Disabled")
    void rejectsEndBeforeStart() {
        // Arrange/act: a window whose end is before its start.
        // Assert: exactly one violation, on field "windowEnd", message "must be after windowStart".
        // Then decide (and test) what an equal start/end should do.
    }
}
