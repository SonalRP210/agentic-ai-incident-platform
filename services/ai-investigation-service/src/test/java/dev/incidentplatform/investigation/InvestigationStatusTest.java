package dev.incidentplatform.investigation;

import static dev.incidentplatform.investigation.InvestigationStatus.*;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class InvestigationStatusTest {

    private static final Set<String> ALLOWED = Set.of(
            "QUEUED->RUNNING", "QUEUED->FAILED",
            "RUNNING->COMPLETED", "RUNNING->PARTIAL", "RUNNING->FAILED");

    /** Exhaustive: every (from, to) pair is either in ALLOWED or forbidden. */
    @ParameterizedTest
    @EnumSource(InvestigationStatus.class)
    void transitionsMatchTheDocumentedStateMachine(InvestigationStatus from) {
        for (InvestigationStatus to : InvestigationStatus.values()) {
            assertThat(from.canTransitionTo(to))
                    .as(from + "->" + to)
                    .isEqualTo(ALLOWED.contains(from + "->" + to));
        }
    }

    @ParameterizedTest
    @EnumSource(InvestigationStatus.class)
    void onlyCompletedPartialFailedAreTerminal(InvestigationStatus s) {
        assertThat(s.isTerminal()).isEqualTo(EnumSet.of(COMPLETED, PARTIAL, FAILED).contains(s));
    }
}
