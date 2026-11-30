package dev.incidentplatform.audit;

import java.util.ArrayList;
import java.util.List;

/** Per-investigation audit trail of model calls, tool calls, policy decisions and validation events. */
public class TraceRecorder {

    private final List<TraceEntry> entries = new ArrayList<>();

    public synchronized void modelCall(long durationMs, Long inputTokens, Long outputTokens, String detail) {
        add(TraceType.MODEL_CALL, null, null, null, durationMs, inputTokens, outputTokens, detail);
    }

    public synchronized void toolCall(String tool, String evidenceId, long durationMs, String error) {
        add(TraceType.TOOL_CALL, tool, error == null ? "ALLOWED" : "FAILED", evidenceId, durationMs, null, null,
                error);
    }

    public synchronized void policyRejection(String tool, String reason) {
        add(TraceType.POLICY_REJECTION, tool, "REJECTED", null, null, null, null, reason);
    }

    public synchronized void validation(String detail) {
        add(TraceType.VALIDATION, null, null, null, null, null, null, detail);
    }

    public synchronized void budget(String detail) {
        add(TraceType.BUDGET, null, null, null, null, null, null, detail);
    }

    public synchronized List<TraceEntry> all() {
        return List.copyOf(entries);
    }

    private void add(TraceType type, String tool, String decision, String evidenceId, Long durationMs,
                     Long in, Long out, String detail) {
        entries.add(new TraceEntry(entries.size() + 1, type, tool, decision, evidenceId, durationMs, in, out,
                detail));
    }
}
