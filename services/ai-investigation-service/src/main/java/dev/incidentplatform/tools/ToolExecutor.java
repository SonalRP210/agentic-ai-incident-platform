package dev.incidentplatform.tools;

import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import jakarta.annotation.PreDestroy;

import org.springframework.stereotype.Component;

/** Runs an authorized tool with a hard timeout (FR-02). Virtual threads: cheap to abandon on timeout. */
@Component
public class ToolExecutor {

    private final ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor();

    public ToolOutput run(PolicyDecision decision, InvestigationScope scope, Duration timeout) throws ToolFailure {
        Future<ToolOutput> f = pool.submit(() -> decision.tool().execute(decision.arguments(), scope));
        try {
            return f.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            f.cancel(true);
            throw new ToolFailure("timed out after " + timeout.toMillis() + " ms");
        } catch (ExecutionException e) {
            throw new ToolFailure("failed: " + e.getCause().getClass().getSimpleName());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ToolFailure("interrupted");
        }
    }

    @PreDestroy
    void shutdown() {
        pool.shutdownNow();
    }

    public static class ToolFailure extends Exception {
        public ToolFailure(String message) {
            super(message);
        }
    }
}
