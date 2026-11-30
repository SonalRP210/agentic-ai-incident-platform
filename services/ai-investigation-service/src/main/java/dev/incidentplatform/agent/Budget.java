package dev.incidentplatform.agent;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/** Tracks spend for one run. Not thread-safe: owned by a single orchestrator invocation. */
final class Budget {

    private final AgentProperties limits;
    private final Clock clock;
    private final Instant startedAt;
    private int steps;
    private long tokens;
    private boolean tokensReported;

    Budget(AgentProperties limits, Clock clock) {
        this.limits = limits;
        this.clock = clock;
        this.startedAt = clock.instant();
    }

    void recordTurn(Long inputTokens, Long outputTokens) {
        steps++;
        if (inputTokens != null || outputTokens != null) {
            tokensReported = true;
            tokens += (inputTokens == null ? 0 : inputTokens) + (outputTokens == null ? 0 : outputTokens);
        }
    }

    /** @return the reason the budget is spent, or empty while there is room for another turn */
    Optional<String> exhaustion() {
        if (steps >= limits.maxSteps()) {
            return Optional.of("step budget of " + limits.maxSteps() + " model turns reached");
        }
        if (tokensReported && tokens >= limits.maxTotalTokens()) {
            return Optional.of("token budget of " + limits.maxTotalTokens() + " reached (" + tokens + ")");
        }
        if (elapsed().compareTo(limits.maxDuration()) >= 0) {
            return Optional.of("time budget of " + limits.maxDuration().toSeconds() + "s reached");
        }
        return Optional.empty();
    }

    int steps() {
        return steps;
    }

    Duration elapsed() {
        return Duration.between(startedAt, clock.instant());
    }
}
