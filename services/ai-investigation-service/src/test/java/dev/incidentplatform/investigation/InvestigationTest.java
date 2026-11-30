package dev.incidentplatform.investigation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.incidentplatform.TestSupport;

class InvestigationTest {

    private final Investigation inv = new Investigation("inv_1", "corr", TestSupport.request(), Clock.systemUTC());

    @Test
    void startsQueued() {
        assertThat(inv.status()).isEqualTo(InvestigationStatus.QUEUED);
    }

    @Test
    void cannotCompleteWithoutRunning() {
        assertThatThrownBy(() -> inv.finish(outcome(InvestigationStatus.COMPLETED)))
                .isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    void finishRequiresTerminalStatus() {
        inv.start();
        assertThatThrownBy(() -> inv.finish(outcome(InvestigationStatus.RUNNING)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void reviewOnlyAfterTerminalAndOnlyOnce() {
        assertThatThrownBy(() -> inv.review(ReviewDecision.ACCEPTED, "sonal", null))
                .isInstanceOf(ReviewConflictException.class);
        inv.start();
        inv.finish(outcome(InvestigationStatus.COMPLETED));
        assertThat(inv.review(ReviewDecision.REJECTED, "sonal", "not convinced").decision())
                .isEqualTo(ReviewDecision.REJECTED);
        assertThatThrownBy(() -> inv.review(ReviewDecision.ACCEPTED, "other", null))
                .isInstanceOf(ReviewConflictException.class);
    }

    private static InvestigationOutcome outcome(InvestigationStatus s) {
        return new InvestigationOutcome(s, null, null, List.of(), List.of(), Usage.NONE, null);
    }
}
